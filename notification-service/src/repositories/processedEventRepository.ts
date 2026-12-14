import { ProcessedEventModel } from '../models/ProcessedEvent';

export const processedEventRepository = {
  async existsByEventId(eventId: string): Promise<boolean> {
    const existing = await ProcessedEventModel.exists({ eventId }).exec();
    return existing !== null;
  },

  /**
   * Attempts to claim an eventId atomically via the unique index on { eventId: 1 }.
   * Returns true if newly claimed, false if already processed.
   */
  async tryClaimEvent(eventId: string, eventType: string): Promise<boolean> {
    try {
      await ProcessedEventModel.create({
        eventId,
        eventType,
        processedAt: new Date(),
      });
      return true;
    } catch (err: unknown) {
      const mongoErr = err as { code?: number };
      if (mongoErr.code === 11000) {
        return false;
      }
      throw err;
    }
  },
};
