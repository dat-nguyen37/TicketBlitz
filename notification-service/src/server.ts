import http from 'http';
import { createApp } from './app';
import { connectDatabase, disconnectDatabase } from './config/database';
import { env } from './config/env';
import { logger } from './config/logger';
import { startKafkaConsumer, stopKafkaConsumer } from './kafka/consumers/ticketBlitzConsumer';
import { initSocketServer } from './realtime/socketServer';

async function bootstrap(): Promise<void> {
  const app = createApp();
  const httpServer = http.createServer(app);

  initSocketServer(httpServer);

  try {
    await connectDatabase();
  } catch (err) {
    logger.warn({ err }, 'MongoDB not reachable at startup; continuing in degraded mode');
  }

  try {
    await startKafkaConsumer();
  } catch (err) {
    logger.warn({ err }, 'Kafka not reachable at startup; continuing in degraded mode');
  }

  httpServer.listen(env.port, () => {
    logger.info({ port: env.port, nodeEnv: env.nodeEnv }, 'TicketBlitz notification-service started');
  });

  const shutdown = async (signal: string) => {
    logger.info({ signal }, 'Shutting down notification-service gracefully');
    httpServer.close(async () => {
      await stopKafkaConsumer().catch(() => undefined);
      await disconnectDatabase().catch(() => undefined);
      process.exit(0);
    });
  };

  process.on('SIGINT', () => void shutdown('SIGINT'));
  process.on('SIGTERM', () => void shutdown('SIGTERM'));
}

void bootstrap();
