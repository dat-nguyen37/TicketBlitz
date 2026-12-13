import mongoose, { Document, Schema } from 'mongoose';

export interface IProcessedEvent extends Document {
  eventId: string;
  eventType: string;
  processedAt: Date;
}

const processedEventSchema = new Schema<IProcessedEvent>(
  {
    eventId: { type: String, required: true },
    eventType: { type: String, required: true },
    processedAt: { type: Date, default: Date.now },
  },
  {
    collection: 'processed_events',
  }
);

// Mandatory unique index for Kafka consumer idempotency (AGENT.md Section 2.3)
processedEventSchema.index({ eventId: 1 }, { unique: true });

export const ProcessedEventModel = mongoose.model<IProcessedEvent>('ProcessedEvent', processedEventSchema);
