import mongoose, { Document, Schema } from 'mongoose';

export interface INotification extends Document {
  userId: string;
  type: 'TICKET_ISSUED' | 'PAYMENT_REFUNDED' | 'SEAT_RELEASED' | 'SYSTEM';
  title: string;
  message: string;
  metadata?: Record<string, unknown>;
  isRead: boolean;
  createdAt: Date;
  updatedAt: Date;
}

const notificationSchema = new Schema<INotification>(
  {
    userId: { type: String, required: true },
    type: {
      type: String,
      required: true,
      enum: ['TICKET_ISSUED', 'PAYMENT_REFUNDED', 'SEAT_RELEASED', 'SYSTEM'],
    },
    title: { type: String, required: true },
    message: { type: String, required: true },
    metadata: { type: Schema.Types.Mixed },
    isRead: { type: Boolean, default: false },
  },
  {
    collection: 'notifications',
    timestamps: true,
  }
);

// Mandatory compound indexes per AGENT.md Section 2.3
notificationSchema.index({ userId: 1, createdAt: -1 });
notificationSchema.index({ userId: 1, isRead: 1 });

export const NotificationModel = mongoose.model<INotification>('Notification', notificationSchema);
