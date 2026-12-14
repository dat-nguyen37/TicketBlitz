import { logger } from '../config/logger';
import { SeatHeldPayload, SeatReleasedPayload } from '../types/events';
import { getSocketServer } from './socketServer';

function safeEmit(room: string, eventName: string, payload: unknown): void {
  try {
    const io = getSocketServer();
    io.to(room).emit(eventName, payload);
  } catch (err) {
    logger.warn({ err, room, eventName }, 'Skipped Socket.IO emit (server not initialized)');
  }
}

export const realtimeEmitter = {
  emitSeatHeld(payload: SeatHeldPayload): void {
    safeEmit(`event:${payload.eventId}`, 'seat:held', {
      eventId: payload.eventId,
      seatCode: payload.seatCode,
      userId: payload.userId,
      status: 'LOCKED',
      expiresAt: payload.expiresAt,
    });
  },

  emitSeatReleased(payload: SeatReleasedPayload): void {
    safeEmit(`event:${payload.eventId}`, 'seat:released', {
      eventId: payload.eventId,
      seatCode: payload.seatCode,
      status: 'AVAILABLE',
      reason: payload.reason,
    });
  },

  emitSeatsSold(eventId: string, seatCodes: string[]): void {
    safeEmit(`event:${eventId}`, 'seat:sold', {
      eventId,
      seatCodes,
      status: 'SOLD',
    });
  },

  emitTicketIssued(userId: string, payload: unknown): void {
    safeEmit(`user:${userId}`, 'ticket:issued', payload);
  },

  emitPaymentRefunded(userId: string, payload: unknown): void {
    safeEmit(`user:${userId}`, 'payment:refunded', payload);
  },

  emitNotification(userId: string, notification: unknown): void {
    safeEmit(`user:${userId}`, 'notification:new', notification);
  },
};
