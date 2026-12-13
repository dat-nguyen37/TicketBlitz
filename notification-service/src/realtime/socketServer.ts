import { Server as HttpServer } from 'http';
import { Server as SocketIOServer, Socket } from 'socket.io';
import { env } from '../config/env';
import { logger } from '../config/logger';
import { socketIoConnectedClients } from '../config/metrics';

let ioInstance: SocketIOServer | null = null;

export function initSocketServer(httpServer: HttpServer): SocketIOServer {
  const io = new SocketIOServer(httpServer, {
    path: '/socket.io',
    cors: {
      origin: [env.frontendUrl, 'http://localhost:8080', 'http://localhost:5173'],
      methods: ['GET', 'POST'],
      credentials: true,
    },
  });

  io.on('connection', (socket: Socket) => {
    socketIoConnectedClients.inc();
    logger.info({ socketId: socket.id }, 'Socket.IO client connected');

    socket.on('join:event', (eventId: string) => {
      if (eventId && typeof eventId === 'string') {
        const room = `event:${eventId}`;
        void socket.join(room);
        logger.debug({ socketId: socket.id, room }, 'Joined event room');
      }
    });

    socket.on('leave:event', (eventId: string) => {
      if (eventId && typeof eventId === 'string') {
        const room = `event:${eventId}`;
        void socket.leave(room);
      }
    });

    socket.on('join:user', (userId: string) => {
      if (userId && typeof userId === 'string') {
        const room = `user:${userId}`;
        void socket.join(room);
        logger.debug({ socketId: socket.id, room }, 'Joined user room');
      }
    });

    socket.on('disconnect', (reason: string) => {
      socketIoConnectedClients.dec();
      logger.info({ socketId: socket.id, reason }, 'Socket.IO client disconnected');
    });
  });

  ioInstance = io;
  return io;
}

export function getSocketServer(): SocketIOServer {
  if (!ioInstance) {
    throw new Error('Socket.IO server has not been initialized');
  }
  return ioInstance;
}
