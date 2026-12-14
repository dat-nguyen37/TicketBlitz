import { Router } from 'express';
import { notificationController } from '../controllers/notificationController';

export const myTicketsRouter = Router();

myTicketsRouter.get('/', notificationController.listMyTickets);
myTicketsRouter.get('/:ticketCode/verify', notificationController.verifyTicket);
