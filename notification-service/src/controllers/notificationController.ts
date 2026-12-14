import { NextFunction, Request, Response } from 'express';
import { notificationService } from '../services/notificationService';
import { qrTicketService } from '../services/qrTicketService';
import { errorResponse, okResponse } from '../types/common';

function getUserId(req: Request): string | null {
  const userId = req.header('X-User-Id');
  return userId && userId.trim().length > 0 ? userId.trim() : null;
}

function parseIntParam(raw: unknown, fallback: number): number {
  if (typeof raw !== 'string') {
    return fallback;
  }
  const parsed = Number.parseInt(raw, 10);
  return Number.isNaN(parsed) ? fallback : parsed;
}

export const notificationController = {
  async listNotifications(req: Request, res: Response, next: NextFunction): Promise<void> {
    try {
      const userId = getUserId(req);
      if (!userId) {
        res.status(401).json(errorResponse('UNAUTHORIZED', 'Missing X-User-Id header', req.traceId));
        return;
      }
      const page = parseIntParam(req.query.page, 0);
      const size = parseIntParam(req.query.size, 12);
      const unreadOnly = req.query.unreadOnly === 'true';

      const data = await notificationService.getUserNotifications(userId, page, size, unreadOnly);
      res.json(okResponse(data, 'Success', req.traceId));
    } catch (err) {
      next(err);
    }
  },

  async unreadCount(req: Request, res: Response, next: NextFunction): Promise<void> {
    try {
      const userId = getUserId(req);
      if (!userId) {
        res.status(401).json(errorResponse('UNAUTHORIZED', 'Missing X-User-Id header', req.traceId));
        return;
      }
      const count = await notificationService.getUnreadCount(userId);
      res.json(okResponse({ unreadCount: count }, 'Success', req.traceId));
    } catch (err) {
      next(err);
    }
  },

  async markAsRead(req: Request, res: Response, next: NextFunction): Promise<void> {
    try {
      const userId = getUserId(req);
      if (!userId) {
        res.status(401).json(errorResponse('UNAUTHORIZED', 'Missing X-User-Id header', req.traceId));
        return;
      }
      const notificationId = Array.isArray(req.params.id) ? req.params.id[0] : req.params.id;
      const updated = await notificationService.markAsRead(notificationId, userId);
      if (!updated) {
        res
          .status(404)
          .json(errorResponse('RESOURCE_NOT_FOUND', 'Notification not found', req.traceId));
        return;
      }
      res.json(okResponse(updated, 'Notification marked as read', req.traceId));
    } catch (err) {
      next(err);
    }
  },

  async markAllAsRead(req: Request, res: Response, next: NextFunction): Promise<void> {
    try {
      const userId = getUserId(req);
      if (!userId) {
        res.status(401).json(errorResponse('UNAUTHORIZED', 'Missing X-User-Id header', req.traceId));
        return;
      }
      const modifiedCount = await notificationService.markAllAsRead(userId);
      res.json(okResponse({ modifiedCount }, 'All notifications marked as read', req.traceId));
    } catch (err) {
      next(err);
    }
  },

  async listMyTickets(req: Request, res: Response, next: NextFunction): Promise<void> {
    try {
      const userId = getUserId(req);
      if (!userId) {
        res.status(401).json(errorResponse('UNAUTHORIZED', 'Missing X-User-Id header', req.traceId));
        return;
      }
      const page = parseIntParam(req.query.page, 0);
      const size = parseIntParam(req.query.size, 12);

      const data = await qrTicketService.getUserTickets(userId, page, size);
      res.json(okResponse(data, 'Success', req.traceId));
    } catch (err) {
      next(err);
    }
  },

  async verifyTicket(req: Request, res: Response, next: NextFunction): Promise<void> {
    try {
      const ticketCode = Array.isArray(req.params.ticketCode)
        ? req.params.ticketCode[0]
        : req.params.ticketCode;
      const result = await qrTicketService.verifyTicket(ticketCode);
      if (!result.ticket) {
        res.status(404).json(errorResponse('RESOURCE_NOT_FOUND', 'Ticket not found', req.traceId));
        return;
      }
      res.json(okResponse(result, result.valid ? 'Ticket is valid' : result.reason || 'Invalid ticket', req.traceId));
    } catch (err) {
      next(err);
    }
  },
};
