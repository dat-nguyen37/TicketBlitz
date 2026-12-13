import { randomUUID } from 'crypto';
import { NextFunction, Request, Response } from 'express';
import { httpRequestsTotal } from '../config/metrics';

declare global {
  namespace Express {
    interface Request {
      traceId: string;
    }
  }
}

export function traceAndMetricsMiddleware(req: Request, res: Response, next: NextFunction): void {
  const incomingTraceId = req.header('X-Trace-Id');
  const traceId = incomingTraceId && incomingTraceId.trim().length > 0 ? incomingTraceId : randomUUID();

  req.traceId = traceId;
  res.setHeader('X-Trace-Id', traceId);

  res.on('finish', () => {
    const route = req.route?.path ? String(req.route.path) : req.path;
    httpRequestsTotal.inc({
      method: req.method,
      route,
      status_code: String(res.statusCode),
    });
  });

  next();
}
