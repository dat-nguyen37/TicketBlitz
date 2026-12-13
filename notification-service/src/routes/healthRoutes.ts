import { Request, Response, Router } from 'express';
import mongoose from 'mongoose';
import { metricsRegistry } from '../config/metrics';
import { okResponse } from '../types/common';

export const healthRouter = Router();

healthRouter.get('/health', (req: Request, res: Response) => {
  const mongoState = mongoose.connection.readyState === 1 ? 'UP' : 'DOWN';
  res.json(
    okResponse(
      {
        status: 'UP',
        service: 'notification-service',
        mongodb: mongoState,
      },
      'Service is healthy',
      req.traceId
    )
  );
});

healthRouter.get('/metrics', async (_req: Request, res: Response) => {
  res.setHeader('Content-Type', metricsRegistry.contentType);
  res.send(await metricsRegistry.metrics());
});
