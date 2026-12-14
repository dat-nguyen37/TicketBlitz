import { Document } from 'mongoose';
import { INotification, NotificationModel } from '../models/Notification';

export type NotificationType = INotification['type'];

export interface CreateNotificationInput {
  userId: string;
  type: NotificationType;
  title: string;
  message: string;
  metadata?: Record<string, unknown>;
}

export type LeanNotification = Omit<INotification, keyof Document> & { _id: unknown };

export const notificationRepository = {
  async create(input: CreateNotificationInput): Promise<LeanNotification> {
    const doc = await NotificationModel.create({
      userId: input.userId,
      type: input.type,
      title: input.title,
      message: input.message,
      metadata: input.metadata,
      isRead: false,
    });
    return doc.toObject() as LeanNotification;
  },

  async findPaginatedByUserId(
    userId: string,
    page: number,
    size: number,
    unreadOnly = false
  ): Promise<{ items: LeanNotification[]; totalElements: number }> {
    const filter: Record<string, unknown> = { userId };
    if (unreadOnly) {
      filter.isRead = false;
    }
    const skip = page * size;
    const [items, totalElements] = await Promise.all([
      NotificationModel.find(filter)
        .sort({ createdAt: -1 })
        .skip(skip)
        .limit(size)
        .lean<LeanNotification[]>()
        .exec(),
      NotificationModel.countDocuments(filter).exec(),
    ]);
    return { items, totalElements };
  },

  async countUnread(userId: string): Promise<number> {
    return NotificationModel.countDocuments({ userId, isRead: false }).exec();
  },

  async markAsRead(notificationId: string, userId: string): Promise<LeanNotification | null> {
    return NotificationModel.findOneAndUpdate(
      { _id: notificationId, userId },
      { $set: { isRead: true } },
      { new: true }
    )
      .lean<LeanNotification | null>()
      .exec();
  },

  async markAllAsRead(userId: string): Promise<number> {
    const result = await NotificationModel.updateMany(
      { userId, isRead: false },
      { $set: { isRead: true } }
    ).exec();
    return result.modifiedCount;
  },
};
