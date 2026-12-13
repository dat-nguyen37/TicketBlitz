import pino from 'pino';
import { env } from './env';

export const logger = pino({
  level: process.env.LOG_LEVEL || 'info',
  messageKey: 'message',
  base: {
    service: env.serviceName,
  },
  formatters: {
    level(label) {
      return { level: label.toUpperCase() };
    },
  },
  timestamp: pino.stdTimeFunctions.isoTime,
});

export function withTrace(traceId?: string) {
  return logger.child({ traceId: traceId || 'system' });
}
