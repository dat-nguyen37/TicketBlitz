import crypto from 'crypto';
import QRCode from 'qrcode';
import { env } from '../config/env';
import {
  CreateETicketInput,
  eTicketRepository,
  LeanETicket,
} from '../repositories/eTicketRepository';
import { buildPageResponse, PageResponse } from '../types/common';
import { TicketIssuedPayload } from '../types/events';

const MAX_PAGE_SIZE = 100;

export function signTicketPayload(
  ticketCode: string,
  orderId: string,
  eventId: string,
  seatCode: string,
  userId: string
): string {
  const data = `${ticketCode}|${orderId}|${eventId}|${seatCode}|${userId}`;
  return crypto.createHmac('sha256', env.qrHmacSecret).update(data).digest('hex');
}

export function verifyTicketSignature(ticket: LeanETicket): boolean {
  const expected = signTicketPayload(
    ticket.ticketCode,
    ticket.orderId,
    ticket.eventId,
    ticket.seatCode,
    ticket.userId
  );
  const expectedBuf = Buffer.from(expected, 'utf8');
  const actualBuf = Buffer.from(ticket.signature, 'utf8');
  if (expectedBuf.length !== actualBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(expectedBuf, actualBuf);
}

function generateTicketCode(orderCode: string, seatCode: string): string {
  const suffix = crypto.randomBytes(3).toString('hex').toUpperCase();
  const cleanOrder = orderCode.replace(/[^A-Z0-9]/gi, '').slice(-6).toUpperCase();
  return `TB-${cleanOrder}-${seatCode.toUpperCase()}-${suffix}`;
}

export const qrTicketService = {
  async issueTicketsForOrder(payload: TicketIssuedPayload): Promise<LeanETicket[]> {
    const startTime = payload.eventStartTime ? new Date(payload.eventStartTime) : new Date();

    const inputs: CreateETicketInput[] = await Promise.all(
      payload.tickets.map(async (seat) => {
        const ticketCode = generateTicketCode(payload.orderCode, seat.seatCode);
        const signature = signTicketPayload(
          ticketCode,
          payload.orderId,
          payload.eventId,
          seat.seatCode,
          payload.userId
        );

        const qrContent = JSON.stringify({
          ticketCode,
          eventId: payload.eventId,
          seatCode: seat.seatCode,
          sig: signature.slice(0, 24),
        });

        const qrCodeDataUrl = await QRCode.toDataURL(qrContent, {
          errorCorrectionLevel: 'M',
          margin: 2,
          width: 280,
          color: {
            dark: '#0F172A',
            light: '#FFFFFF',
          },
        });

        return {
          ticketCode,
          orderId: payload.orderId,
          orderCode: payload.orderCode,
          userId: payload.userId,
          eventId: payload.eventId,
          eventName: payload.eventName,
          venue: payload.venue,
          eventStartTime: startTime,
          seatCode: seat.seatCode,
          tierName: seat.tierName,
          price: Number(seat.price),
          qrCodeDataUrl,
          signature,
          status: 'VALID' as const,
        };
      })
    );

    return eTicketRepository.bulkInsertIgnoreDuplicates(inputs);
  },

  async getUserTickets(userId: string, page: number, size: number): Promise<PageResponse<LeanETicket>> {
    const safePage = Math.max(0, page);
    const safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
    const { items, totalElements } = await eTicketRepository.findPaginatedByUserId(
      userId,
      safePage,
      safeSize
    );
    return buildPageResponse(items, safePage, safeSize, totalElements);
  },

  async verifyTicket(ticketCode: string): Promise<{
    valid: boolean;
    ticket: LeanETicket | null;
    reason?: string;
  }> {
    const ticket = await eTicketRepository.findByTicketCode(ticketCode);
    if (!ticket) {
      return { valid: false, ticket: null, reason: 'Ticket not found' };
    }
    const signatureOk = verifyTicketSignature(ticket);
    if (!signatureOk) {
      return { valid: false, ticket, reason: 'Invalid HMAC signature' };
    }
    if (ticket.status !== 'VALID') {
      return { valid: false, ticket, reason: `Ticket status is ${ticket.status}` };
    }
    return { valid: true, ticket };
  },
};
