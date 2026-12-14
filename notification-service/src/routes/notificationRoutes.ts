import { Router } from 'express';
import { notificationController } from '../controllers/notificationController';

export const notificationRouter = Router();

notificationRouter.get('/', notificationController.listNotifications);
notificationRouter.get('/unread-count', notificationController.unreadCount);
notificationRouter.get('/my-tickets', notificationController.listMyTickets);
notificationRouter.patch('/read-all', notificationController.markAllAsRead);
notificationRouter.patch('/:id/read', notificationController.markAsRead);
