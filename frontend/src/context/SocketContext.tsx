import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';
import { io, Socket } from 'socket.io-client';
import { useQueryClient } from '@tanstack/react-query';
import { useAuth } from './AuthContext';
import { useToast } from './ToastContext';

interface SocketContextValue {
  socket: Socket | null;
  connected: boolean;
}

const SocketContext = createContext<SocketContextValue>({ socket: null, connected: false });

export function SocketProvider({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const [socket, setSocket] = useState<Socket | null>(null);
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    const socketUrl = import.meta.env.VITE_SOCKET_URL || window.location.origin;
    const s = io(socketUrl, {
      path: '/socket.io',
      transports: ['websocket', 'polling'],
      reconnectionAttempts: 10,
      reconnectionDelay: 1500,
    });

    s.on('connect', () => {
      setConnected(true);
      if (user?.id) {
        s.emit('join:user', user.id);
      }
    });

    s.on('disconnect', () => {
      setConnected(false);
    });

    s.on('ticket:issued', (payload: { orderCode?: string; eventName?: string; ticketCount?: number }) => {
      showToast(
        'Xuất vé điện tử thành công',
        `Đơn ${payload.orderCode || ''} đã phát hành ${payload.ticketCount || 1} vé cho ${payload.eventName || 'sự kiện'}.`,
        'success'
      );
      void queryClient.invalidateQueries({ queryKey: ['my-tickets'] });
      void queryClient.invalidateQueries({ queryKey: ['orders'] });
      void queryClient.invalidateQueries({ queryKey: ['notifications'] });
    });

    s.on('payment:refunded', (payload: { orderCode?: string; refundAmount?: number; reason?: string }) => {
      showToast(
        'Hoàn tiền tự động vào Ví',
        `Đơn ${payload.orderCode || ''} đã được hoàn tiền vào ví nội bộ. ${payload.reason || ''}`,
        'warning'
      );
      void queryClient.invalidateQueries({ queryKey: ['wallet'] });
      void queryClient.invalidateQueries({ queryKey: ['wallet-transactions'] });
      void queryClient.invalidateQueries({ queryKey: ['orders'] });
      void queryClient.invalidateQueries({ queryKey: ['notifications'] });
    });

    s.on('notification:new', () => {
      void queryClient.invalidateQueries({ queryKey: ['notifications'] });
      void queryClient.invalidateQueries({ queryKey: ['notifications-unread'] });
    });

    setSocket(s);

    return () => {
      s.disconnect();
      setSocket(null);
      setConnected(false);
    };
  }, [queryClient, showToast, user?.id]);

  useEffect(() => {
    if (socket && connected && user?.id) {
      socket.emit('join:user', user.id);
    }
  }, [socket, connected, user?.id]);

  const value = useMemo(() => ({ socket, connected }), [socket, connected]);

  return <SocketContext.Provider value={value}>{children}</SocketContext.Provider>;
}

export function useSocket(): SocketContextValue {
  return useContext(SocketContext);
}
