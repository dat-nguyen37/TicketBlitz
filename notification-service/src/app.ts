import cors from 'cors';
import express, { Express, NextFunction, Request, Response } from 'express';
import { env } from './config/env';
import { withTrace } from './config/logger';
import { traceAndMetricsMiddleware } from './middleware/traceMiddleware';
import { healthRouter } from './routes/healthRoutes';
import { myTicketsRouter } from './routes/myTicketsRoutes';
import { notificationRouter } from './routes/notificationRoutes';
import { errorResponse } from './types/common';

export function createApp(): Express {
  const app = express();

  app.use(
    cors({
      origin: [env.frontendUrl, 'http://localhost:8080', 'http://localhost:5173'],
      credentials: true,
    })
  );
  app.use(express.json());
  app.use(traceAndMetricsMiddleware);

  app.use('/', healthRouter);
  app.use('/api/notifications', notificationRouter);
  app.use('/api/my-tickets', myTicketsRouter);

  app.use((req: Request, res: Response) => {
    res.status(404).json(errorResponse('RESOURCE_NOT_FOUND', `Route not found: ${req.path}`, req.traceId));
  });

  app.use((err: Error, req: Request, res: Response, _next: NextFunction) => {
    withTrace(req.traceId).error({ err }, 'Unhandled error in notification-service');
    res.status(500).json(errorResponse('INTERNAL_ERROR', 'Internal server error', req.traceId));
  });

  return app;
}
