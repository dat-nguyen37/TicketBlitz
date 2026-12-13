import mongoose from 'mongoose';
import { env } from './env';
import { logger } from './logger';

export async function connectDatabase(): Promise<void> {
  await mongoose.connect(env.mongoUri);
  logger.info({ mongoUri: env.mongoUri.replace(/\/\/.*@/, '//***@') }, 'Connected to MongoDB');
}

export async function disconnectDatabase(): Promise<void> {
  await mongoose.disconnect();
  logger.info('Disconnected from MongoDB');
}
