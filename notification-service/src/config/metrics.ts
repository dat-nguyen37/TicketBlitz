import client from 'prom-client';
import { env } from './env';

export const metricsRegistry = new client.Registry();

metricsRegistry.setDefaultLabels({
  service: env.serviceName,
});

client.collectDefaultMetrics({
  register: metricsRegistry,
});

export const httpRequestsTotal = new client.Counter({
  name: 'notification_http_requests_total',
  help: 'Total number of HTTP requests handled by notification-service',
  labelNames: ['method', 'route', 'status_code'],
  registers: [metricsRegistry],
});

export const socketIoConnectedClients = new client.Gauge({
  name: 'notification_socketio_connected_clients',
  help: 'Current number of connected Socket.IO clients',
  registers: [metricsRegistry],
});

export const kafkaMessagesProcessedTotal = new client.Counter({
  name: 'notification_kafka_messages_processed_total',
  help: 'Total Kafka messages processed by notification-service',
  labelNames: ['topic', 'status'],
  registers: [metricsRegistry],
});
