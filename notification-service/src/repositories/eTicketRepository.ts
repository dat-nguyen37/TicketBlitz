import { Document } from 'mongoose';
import { ETicketModel, IETicket } from '../models/ETicket';

export interface CreateETicketInput {
  ticketCode: string;
  orderId: string;
  orderCode: string;
  userId: string;
  eventId: string;
  eventName: string;
  venue: string;
  eventStartTime: Date;
  seatCode: string;
  tierName: string;
  price: number;
  qrCodeDataUrl: string;
  signature: string;
  status?: 'VALID' | 'CHECKED_IN' | 'CANCELLED';
}

export type LeanETicket = Omit<IETicket, keyof Document> & { _id: unknown };

export const eTicketRepository = {
  async findPaginatedByUserId(
    userId: string,
    page: number,
    size: number
  ): Promise<{ items: LeanETicket[]; totalElements: number }> {
    const skip = page * size;
    const [items, totalElements] = await Promise.all([
      ETicketModel.find({ userId })
        .sort({ createdAt: -1 })
        .skip(skip)
        .limit(size)
        .lean<LeanETicket[]>()
        .exec(),
      ETicketModel.countDocuments({ userId }).exec(),
    ]);
    return { items, totalElements };
  },

  async findByTicketCode(ticketCode: string): Promise<LeanETicket | null> {
    return ETicketModel.findOne({ ticketCode }).lean<LeanETicket | null>().exec();
  },

  async bulkInsertIgnoreDuplicates(tickets: CreateETicketInput[]): Promise<LeanETicket[]> {
    if (tickets.length === 0) {
      return [];
    }
    try {
      const inserted = await ETicketModel.insertMany(tickets, { ordered: false });
      return inserted.map((doc) => doc.toObject() as LeanETicket);
    } catch (err: unknown) {
      // Ignore duplicate key errors (11000) for idempotent replay safety
      const mongoErr = err as { code?: number; insertedDocs?: Array<{ toObject: () => unknown }> };
      if (mongoErr.code === 11000) {
        return (mongoErr.insertedDocs || []).map((d) => d.toObject() as LeanETicket);
      }
      throw err;
    }
  },
};
