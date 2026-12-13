import dotenv from 'dotenv';

dotenv.config();

export const env = {
  port: Number(process.env.NOTIFICATION_SERVICE_PORT || 8083),
  nodeEnv: process.env.NODE_ENV || 'development',
  serviceName: 'notification-service',
  mongoUri:
    process.env.MONGO_URI ||
    'mongodb://ticketblitz:ticketblitz_secret@localhost:27017/notif_db?authSource=admin',
  kafkaBrokers: (process.env.KAFKA_BOOTSTRAP_SERVERS || 'localhost:9092')
    .split(',')
    .map((b) => b.trim())
    .filter(Boolean),
  kafkaGroupId: process.env.KAFKA_GROUP_ID || 'notification-service-group',
  frontendUrl: process.env.FRONTEND_URL || 'http://localhost:5173',
  qrHmacSecret: process.env.QR_HMAC_SECRET || 'TicketBlitzQrHmacSigningSecret2026!',
} as const;
