import { realtimeEmitter } from '../realtime/realtimeEmitter';
import {
  LeanNotification,
  notificationRepository,
  NotificationType,
} from '../repositories/notificationRepository';
import { buildPageResponse, PageResponse } from '../types/common';

const MAX_PAGE_SIZE = 100;

export const notificationService = {
  async createAndPush(
    userId: string,
    type: NotificationType,
    title: string,
    message: string,
    metadata?: Record<string, unknown>
  ): Promise<LeanNotification> {
    const saved = await notificationRepository.create({
      userId,
      type,
      title,
      message,
      metadata,
    });
    realtimeEmitter.emitNotification(userId, saved);
    return saved;
  },

  async getUserNotifications(
    userId: string,
    page: number,
    size: number,
    unreadOnly = false
  ): Promise<PageResponse<LeanNotification>> {
    const safePage = Math.max(0, page);
    const safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
    const { items, totalElements } = await notificationRepository.findPaginatedByUserId(
      userId,
      safePage,
      safeSize,
      unreadOnly
    );
    return buildPageResponse(items, safePage, safeSize, totalElements);
  },

  async getUnreadCount(userId: string): Promise<number> {
    return notificationRepository.countUnread(userId);
  },

  async markAsRead(notificationId: string, userId: string): Promise<LeanNotification | null> {
    return notificationRepository.markAsRead(notificationId, userId);
  },

  async markAllAsRead(userId: string): Promise<number> {
    return notificationRepository.markAllAsRead(userId);
  },
};
