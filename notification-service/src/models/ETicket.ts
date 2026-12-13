import mongoose, { Document, Schema } from 'mongoose';

export interface IETicket extends Document {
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
  status: 'VALID' | 'CHECKED_IN' | 'CANCELLED';
  createdAt: Date;
  updatedAt: Date;
}

const eTicketSchema = new Schema<IETicket>(
  {
    ticketCode: { type: String, required: true },
    orderId: { type: String, required: true },
    orderCode: { type: String, required: true },
    userId: { type: String, required: true },
    eventId: { type: String, required: true },
    eventName: { type: String, required: true },
    venue: { type: String, required: true },
    eventStartTime: { type: Date, required: true },
    seatCode: { type: String, required: true },
    tierName: { type: String, required: true },
    price: { type: Number, required: true },
    qrCodeDataUrl: { type: String, required: true },
    signature: { type: String, required: true },
    status: {
      type: String,
      required: true,
      enum: ['VALID', 'CHECKED_IN', 'CANCELLED'],
      default: 'VALID',
    },
  },
  {
    collection: 'e_tickets',
    timestamps: true,
  }
);

// Mandatory indexes per AGENT.md Section 2.3
eTicketSchema.index({ ticketCode: 1 }, { unique: true });
eTicketSchema.index({ eventId: 1, seatCode: 1 }, { unique: true });
eTicketSchema.index({ userId: 1, createdAt: -1 });

export const ETicketModel = mongoose.model<IETicket>('ETicket', eTicketSchema);
