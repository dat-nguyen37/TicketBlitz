import { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Bell,
  Compass,
  LogOut,
  ShieldCheck,
  Ticket,
  Wallet,
  Zap,
  CheckCheck,
  Menu,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useSocket } from '../context/SocketContext';
import { apiRequest } from '../lib/apiClient';
import { formatDateTime } from '../lib/format';
import type { NotificationItem, PageResponse } from '../types/api';

export function Navbar() {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const { connected } = useSocket();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [notifOpen, setNotifOpen] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);

  const { data: unreadData } = useQuery({
    queryKey: ['notifications-unread'],
    queryFn: () => apiRequest<{ unreadCount: number }>('/api/notifications/unread-count'),
    enabled: isAuthenticated,
    staleTime: 30_000,
  });

  const { data: notifPage } = useQuery({
    queryKey: ['notifications', 0, 8],
    queryFn: () =>
      apiRequest<PageResponse<NotificationItem>>('/api/notifications?page=0&size=8'),
    enabled: isAuthenticated && notifOpen,
  });

  const markAllRead = useMutation({
    mutationFn: () => apiRequest('/api/notifications/read-all', { method: 'PATCH' }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['notifications'] });
      void queryClient.invalidateQueries({ queryKey: ['notifications-unread'] });
    },
  });

  const unreadCount = unreadData?.unreadCount ?? 0;

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    `flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
      isActive
        ? 'bg-violet-500/15 text-violet-300'
        : 'text-zinc-400 hover:bg-zinc-800/70 hover:text-zinc-100'
    }`;

  return (
    <header className="sticky top-0 z-40 border-b border-zinc-800/80 bg-zinc-950/85 backdrop-blur-xl">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6 lg:px-8">
        <div className="flex items-center gap-8">
          <Link to="/" className="flex items-center gap-2.5 group">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-violet-500 to-fuchsia-600 shadow-lg shadow-violet-500/25">
              <Zap className="h-5 w-5 text-white" />
            </div>
            <div>
              <span className="text-lg font-extrabold tracking-tight text-white">
                Ticket<span className="text-violet-400">Blitz</span>
              </span>
              <span
                className="ml-2 inline-flex items-center gap-1 rounded-full bg-zinc-900 px-2 py-0.5 text-[10px] font-medium text-zinc-400 border border-zinc-800"
                title={connected ? 'Kết nối thời gian thực đang hoạt động' : 'Đang kết nối lại...'}
              >
                <span
                  className={`h-1.5 w-1.5 rounded-full ${
                    connected ? 'bg-emerald-400 animate-pulse' : 'bg-zinc-500'
                  }`}
                />
                LIVE
              </span>
            </div>
          </Link>

          <nav className="hidden md:flex items-center gap-1">
            <NavLink to="/" end className={navLinkClass}>
              <Compass className="h-4 w-4" />
              Khám phá
            </NavLink>
            {isAuthenticated && (
              <>
                <NavLink to="/my-tickets" className={navLinkClass}>
                  <Ticket className="h-4 w-4" />
                  Vé của tôi
                </NavLink>
                <NavLink to="/wallet" className={navLinkClass}>
                  <Wallet className="h-4 w-4" />
                  Ví điện tử
                </NavLink>
              </>
            )}
            {isAdmin && (
              <NavLink to="/admin" className={navLinkClass}>
                <ShieldCheck className="h-4 w-4" />
                Quản trị
              </NavLink>
            )}
          </nav>
        </div>

        <div className="flex items-center gap-3">
          {isAuthenticated ? (
            <>
              <div className="relative">
                <button
                  type="button"
                  onClick={() => setNotifOpen((prev) => !prev)}
                  className="relative flex h-9 w-9 items-center justify-center rounded-lg border border-zinc-800 bg-zinc-900/80 text-zinc-300 hover:border-zinc-700 hover:text-white transition-colors"
                  aria-label="Thông báo"
                >
                  <Bell className="h-4 w-4" />
                  {unreadCount > 0 && (
                    <span className="absolute -top-1 -right-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-fuchsia-500 px-1 text-[10px] font-bold text-white">
                      {unreadCount > 9 ? '9+' : unreadCount}
                    </span>
                  )}
                </button>

                {notifOpen && (
                  <div className="absolute right-0 mt-2 w-80 sm:w-96 rounded-2xl border border-zinc-800 bg-zinc-900/95 p-3 shadow-2xl backdrop-blur-xl">
                    <div className="flex items-center justify-between border-b border-zinc-800 pb-2.5 mb-2">
                      <span className="text-sm font-semibold text-white">Thông báo</span>
                      {unreadCount > 0 && (
                        <button
                          type="button"
                          onClick={() => markAllRead.mutate()}
                          className="inline-flex items-center gap-1 text-xs font-medium text-violet-400 hover:text-violet-300"
                        >
                          <CheckCheck className="h-3.5 w-3.5" />
                          Đọc tất cả
                        </button>
                      )}
                    </div>
                    <div className="max-h-80 overflow-y-auto space-y-1.5">
                      {notifPage?.items?.length ? (
                        notifPage.items.map((item) => (
                          <div
                            key={item._id}
                            className={`rounded-xl p-2.5 text-xs transition-colors ${
                              item.isRead
                                ? 'bg-zinc-950/40 text-zinc-400'
                                : 'bg-violet-500/10 border border-violet-500/20 text-zinc-200'
                            }`}
                          >
                            <p className="font-semibold text-zinc-100">{item.title}</p>
                            <p className="mt-0.5 text-zinc-400 leading-relaxed">{item.message}</p>
                            <p className="mt-1 text-[10px] text-zinc-500">
                              {formatDateTime(item.createdAt)}
                            </p>
                          </div>
                        ))
                      ) : (
                        <p className="py-8 text-center text-xs text-zinc-500">
                          Chưa có thông báo nào.
                        </p>
                      )}
                    </div>
                  </div>
                )}
              </div>

              <div className="hidden sm:flex items-center gap-2.5 rounded-xl border border-zinc-800 bg-zinc-900/60 px-3 py-1.5">
                <div className="flex h-7 w-7 items-center justify-center rounded-full bg-violet-500/20 text-xs font-bold text-violet-300">
                  {user?.fullName?.charAt(0).toUpperCase() || 'U'}
                </div>
                <div className="leading-tight">
                  <p className="text-xs font-semibold text-zinc-100 max-w-[120px] truncate">
                    {user?.fullName}
                  </p>
                  <p className="text-[10px] text-zinc-400">{user?.role}</p>
                </div>
              </div>

              <button
                type="button"
                onClick={() => {
                  logout();
                  navigate('/');
                }}
                className="flex h-9 w-9 items-center justify-center rounded-lg border border-zinc-800 bg-zinc-900/80 text-zinc-400 hover:border-rose-500/40 hover:text-rose-400 transition-colors"
                title="Đăng xuất"
              >
                <LogOut className="h-4 w-4" />
              </button>
            </>
          ) : (
            <Link
              to="/login"
              className="rounded-xl bg-gradient-to-r from-violet-600 to-fuchsia-600 px-4 py-2 text-sm font-semibold text-white shadow-lg shadow-violet-600/25 hover:brightness-110 transition-all"
            >
              Đăng nhập
            </Link>
          )}

          <button
            type="button"
            onClick={() => setMobileOpen((prev) => !prev)}
            className="md:hidden flex h-9 w-9 items-center justify-center rounded-lg border border-zinc-800 text-zinc-300"
            aria-label="Menu"
          >
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </div>

      {mobileOpen && (
        <div className="md:hidden border-t border-zinc-800 bg-zinc-950 px-4 py-3 space-y-1">
          <NavLink to="/" end className={navLinkClass} onClick={() => setMobileOpen(false)}>
            <Compass className="h-4 w-4" />
            Khám phá
          </NavLink>
          {isAuthenticated && (
            <>
              <NavLink to="/my-tickets" className={navLinkClass} onClick={() => setMobileOpen(false)}>
                <Ticket className="h-4 w-4" />
                Vé của tôi
              </NavLink>
              <NavLink to="/wallet" className={navLinkClass} onClick={() => setMobileOpen(false)}>
                <Wallet className="h-4 w-4" />
                Ví điện tử
              </NavLink>
            </>
          )}
          {isAdmin && (
            <NavLink to="/admin" className={navLinkClass} onClick={() => setMobileOpen(false)}>
              <ShieldCheck className="h-4 w-4" />
              Quản trị
            </NavLink>
          )}
        </div>
      )}
    </header>
  );
}
