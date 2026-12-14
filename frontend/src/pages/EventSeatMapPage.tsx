import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  Calendar,
  Clock,
  MapPin,
  ShieldCheck,
  Sparkles,
  Users,
  ArrowRight,
  Trash2,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useSocket } from '../context/SocketContext';
import { useToast } from '../context/ToastContext';
import { apiRequest } from '../lib/apiClient';
import { CATEGORY_LABELS, formatCountdown, formatDateTime, formatVnd } from '../lib/format';
import type { EventDetail, HoldSeatsResponse, SeatItem, SeatMapResponse } from '../types/api';

export function EventSeatMapPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { user, isAuthenticated } = useAuth();
  const { socket } = useSocket();
  const { showToast } = useToast();

  const [countdownSeconds, setCountdownSeconds] = useState<number>(0);

  const { data: event, isLoading: loadingEvent } = useQuery({
    queryKey: ['event-detail', eventId],
    queryFn: () => apiRequest<EventDetail>(`/api/events/${eventId}`),
    enabled: Boolean(eventId),
  });

  const { data: seatMap, isLoading: loadingSeats } = useQuery({
    queryKey: ['event-seats', eventId],
    queryFn: () => apiRequest<SeatMapResponse>(`/api/events/${eventId}/seats`),
    enabled: Boolean(eventId),
    refetchOnMount: 'always',
  });

  // Subscribe to realtime Socket.IO seat updates for this event
  useEffect(() => {
    if (!socket || !eventId) return;

    socket.emit('join:event', eventId);

    const handleSeatHeld = (payload: { eventId: string; seatCode: string; userId: string }) => {
      if (payload.eventId !== eventId) return;
      queryClient.setQueryData<SeatMapResponse>(['event-seats', eventId], (prev) => {
        if (!prev) return prev;
        return {
          ...prev,
          seats: prev.seats.map((s) =>
            s.seatCode === payload.seatCode
              ? { ...s, status: 'LOCKED', lockedByUserId: payload.userId }
              : s
          ),
        };
      });
    };

    const handleSeatReleased = (payload: { eventId: string; seatCode: string }) => {
      if (payload.eventId !== eventId) return;
      queryClient.setQueryData<SeatMapResponse>(['event-seats', eventId], (prev) => {
        if (!prev) return prev;
        return {
          ...prev,
          seats: prev.seats.map((s) =>
            s.seatCode === payload.seatCode
              ? { ...s, status: 'AVAILABLE', lockedByUserId: null }
              : s
          ),
        };
      });
    };

    const handleSeatsSold = (payload: { eventId: string; seatCodes: string[] }) => {
      if (payload.eventId !== eventId) return;
      const soldSet = new Set(payload.seatCodes);
      queryClient.setQueryData<SeatMapResponse>(['event-seats', eventId], (prev) => {
        if (!prev) return prev;
        return {
          ...prev,
          seats: prev.seats.map((s) =>
            soldSet.has(s.seatCode)
              ? { ...s, status: 'SOLD', lockedByUserId: null }
              : s
          ),
        };
      });
    };

    socket.on('seat:held', handleSeatHeld);
    socket.on('seat:released', handleSeatReleased);
    socket.on('seat:sold', handleSeatsSold);

    return () => {
      socket.emit('leave:event', eventId);
      socket.off('seat:held', handleSeatHeld);
      socket.off('seat:released', handleSeatReleased);
      socket.off('seat:sold', handleSeatsSold);
    };
  }, [socket, eventId, queryClient]);

  const myHeldSeats = useMemo(() => {
    if (!seatMap || !user) return [];
    return seatMap.seats.filter(
      (s) => s.status === 'LOCKED' && s.lockedByUserId === user.id
    );
  }, [seatMap, user]);

  // Sync countdown directly from real Redis TTL whenever seatMap updates (e.g. navigating back & re-entering)
  useEffect(() => {
    if (!seatMap || !user) return;
    const held = seatMap.seats.filter(
      (s) => s.status === 'LOCKED' && s.lockedByUserId === user.id
    );
    if (held.length === 0) {
      setCountdownSeconds(0);
      return;
    }
    const ttls = held
      .map((s) => s.holdRemainingSeconds)
      .filter((v): v is number => typeof v === 'number' && v >= 0);
    if (ttls.length > 0) {
      setCountdownSeconds(Math.min(...ttls));
    }
  }, [seatMap, user]);

  // Smooth 1-second countdown tick while user has active held seats
  const isCounting = countdownSeconds > 0;
  useEffect(() => {
    if (!isCounting) return;
    const timer = window.setInterval(() => {
      setCountdownSeconds((prev) => {
        if (prev <= 1) {
          void queryClient.invalidateQueries({ queryKey: ['event-seats', eventId] });
          return 0;
        }
        return prev - 1;
      });
    }, 1000);
    return () => window.clearInterval(timer);
  }, [isCounting, eventId, queryClient]);

  const totalSelectedAmount = useMemo(
    () => myHeldSeats.reduce((sum, s) => sum + Number(s.price), 0),
    [myHeldSeats]
  );

  const groupedRows = useMemo(() => {
    if (!seatMap) return [];
    const map = new Map<string, SeatItem[]>();
    for (const seat of seatMap.seats) {
      const list = map.get(seat.rowLabel) || [];
      list.push(seat);
      map.set(seat.rowLabel, list);
    }
    return Array.from(map.entries());
  }, [seatMap]);

  const holdMutation = useMutation({
    mutationFn: (seatCodes: string[]) =>
      apiRequest<HoldSeatsResponse>(`/api/events/${eventId}/seats/hold`, {
        method: 'POST',
        body: JSON.stringify({ seatCodes }),
      }),
    onSuccess: (res) => {
      setCountdownSeconds(res.uiCountdownSeconds || 300);
      void queryClient.invalidateQueries({ queryKey: ['event-seats', eventId] });
      showToast(
        'Đã giữ ghế thành công',
        `Ghế ${res.seats.map((s) => s.seatCode).join(', ')} được giữ trong 05:00.`,
        'success'
      );
    },
    onError: (err) => {
      showToast(
        'Không thể giữ ghế',
        err instanceof Error ? err.message : 'Ghế có thể đã được người khác chọn.',
        'error'
      );
      void queryClient.invalidateQueries({ queryKey: ['event-seats', eventId] });
    },
  });

  const releaseMutation = useMutation({
    mutationFn: (seatCodes: string[]) =>
      apiRequest<void>(`/api/events/${eventId}/seats/release`, {
        method: 'POST',
        body: JSON.stringify({ seatCodes }),
      }),
    onSuccess: (_res, seatCodes) => {
      void queryClient.invalidateQueries({ queryKey: ['event-seats', eventId] });
      showToast('Đã nhả ghế', `Ghế ${seatCodes.join(', ')} đã trở về trạng thái trống.`, 'info');
    },
    onError: (err) => {
      showToast('Lỗi nhả ghế', err instanceof Error ? err.message : 'Thử lại sau.', 'error');
    },
  });

  const handleSeatClick = (seat: SeatItem) => {
    if (!isAuthenticated) {
      showToast('Vui lòng đăng nhập', 'Bạn cần đăng nhập để chọn và giữ ghế.', 'warning');
      navigate('/login', { state: { from: `/events/${eventId}` } });
      return;
    }

    if (seat.status === 'SOLD' || seat.status === 'BLOCKED') {
      return;
    }

    const isMine = seat.status === 'LOCKED' && seat.lockedByUserId === user?.id;
    if (isMine) {
      releaseMutation.mutate([seat.seatCode]);
      return;
    }

    if (seat.status === 'LOCKED') {
      showToast('Ghế đang được giữ', `Ghế ${seat.seatCode} đang được khách hàng khác giữ chỗ.`, 'warning');
      return;
    }

    if (myHeldSeats.length >= 6) {
      showToast('Giới hạn số ghế', 'Bạn chỉ có thể giữ tối đa 6 ghế cùng lúc.', 'warning');
      return;
    }

    holdMutation.mutate([seat.seatCode]);
  };

  const handleProceedCheckout = () => {
    if (!event || myHeldSeats.length === 0) return;
    navigate('/checkout', {
      state: {
        event: {
          id: event.id,
          title: event.title,
          venue: event.venue,
          city: event.city,
          startTime: event.startTime,
          bannerUrl: event.bannerUrl,
        },
        seats: myHeldSeats.map((s) => ({
          seatCode: s.seatCode,
          tierName: s.tierName,
          unitPrice: Number(s.price),
        })),
        countdownSeconds,
      },
    });
  };

  if (loadingEvent || loadingSeats) {
    return (
      <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
        <div className="h-96 animate-pulse rounded-3xl bg-zinc-900/70 border border-zinc-800" />
      </div>
    );
  }

  if (!event || !seatMap) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-20 text-center">
        <p className="text-lg font-semibold text-white">Không tìm thấy sự kiện</p>
        <Link to="/" className="mt-4 inline-flex items-center gap-2 text-sm text-violet-400">
          <ArrowLeft className="h-4 w-4" />
          Quay lại trang chủ
        </Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <Link
        to="/"
        className="mb-6 inline-flex items-center gap-2 text-xs font-medium text-zinc-400 hover:text-white transition-colors"
      >
        <ArrowLeft className="h-4 w-4" />
        Quay lại danh sách sự kiện
      </Link>

      {/* Event Header Card */}
      <div className="relative mb-8 overflow-hidden rounded-3xl border border-zinc-800 bg-zinc-900/70">
        <div className="grid grid-cols-1 lg:grid-cols-12">
          <div className="relative h-56 lg:h-auto lg:col-span-5">
            <img
              src={event.bannerUrl}
              alt={event.title}
              className="h-full w-full object-cover"
            />
            <div className="absolute inset-0 bg-gradient-to-r from-transparent to-zinc-900/90 hidden lg:block" />
          </div>
          <div className="p-6 sm:p-8 lg:col-span-7 flex flex-col justify-center">
            <div className="flex flex-wrap items-center gap-2 mb-3">
              <span className="rounded-full bg-violet-500/15 border border-violet-500/30 px-3 py-1 text-xs font-semibold text-violet-300">
                {CATEGORY_LABELS[event.category]}
              </span>
              <span className="rounded-full bg-zinc-800 px-3 py-1 text-xs font-medium text-zinc-300">
                {event.organizer}
              </span>
            </div>
            <h1 className="text-2xl sm:text-3xl font-extrabold text-white">{event.title}</h1>
            <p className="mt-2.5 text-sm text-zinc-400 leading-relaxed">{event.description}</p>
            <div className="mt-5 flex flex-wrap gap-5 text-xs text-zinc-300">
              <span className="inline-flex items-center gap-2">
                <Calendar className="h-4 w-4 text-violet-400" />
                {formatDateTime(event.startTime)}
              </span>
              <span className="inline-flex items-center gap-2">
                <MapPin className="h-4 w-4 text-fuchsia-400" />
                {event.venue}, {event.city}
              </span>
              <span className="inline-flex items-center gap-2">
                <Users className="h-4 w-4 text-emerald-400" />
                Còn {seatMap.availableCount}/{seatMap.totalSeats} ghế trống
              </span>
            </div>
          </div>
        </div>
      </div>

      {/* Seat Map + Sticky Order Summary */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
        {/* Left: Interactive Seat Map */}
        <div className="lg:col-span-8 rounded-3xl border border-zinc-800 bg-zinc-900/50 p-6 sm:p-8">
          <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
            <div>
              <h2 className="text-lg font-bold text-white flex items-center gap-2">
                <Sparkles className="h-5 w-5 text-violet-400" />
                Sơ đồ ghế tương tác
              </h2>
              <p className="text-xs text-zinc-400 mt-0.5">
                Cập nhật trạng thái thời gian thực — nhấn vào ghế xanh để khóa giữ chỗ ngay
              </p>
            </div>

            {/* Color Legend (AGENT.md 3.2: Xanh trống, Vàng đang giữ, Xám đã bán, Tím ghế của bạn) */}
            <div className="flex flex-wrap items-center gap-3 text-xs">
              <span className="inline-flex items-center gap-1.5 text-zinc-300">
                <span className="h-3.5 w-3.5 rounded-md bg-emerald-500/25 border border-emerald-400" />
                Trống
              </span>
              <span className="inline-flex items-center gap-1.5 text-zinc-300">
                <span className="h-3.5 w-3.5 rounded-md bg-violet-600 border border-violet-400" />
                Ghế của bạn
              </span>
              <span className="inline-flex items-center gap-1.5 text-zinc-300">
                <span className="h-3.5 w-3.5 rounded-md bg-amber-500/25 border border-amber-400" />
                Đang giữ
              </span>
              <span className="inline-flex items-center gap-1.5 text-zinc-300">
                <span className="h-3.5 w-3.5 rounded-md bg-zinc-800 border border-zinc-700" />
                Đã bán
              </span>
            </div>
          </div>

          {/* Stage Banner */}
          <div className="mb-10">
            <div className="mx-auto max-w-lg rounded-b-3xl border border-violet-500/30 bg-gradient-to-b from-violet-600/25 to-violet-950/10 py-3 text-center shadow-[0_12px_40px_-10px_rgba(139,92,246,0.45)]">
              <span className="text-xs font-bold uppercase tracking-[0.35em] text-violet-200">
                SÂN KHẤU CHÍNH • STAGE
              </span>
            </div>
          </div>

          {/* Tier Price Strip */}
          <div className="mb-8 flex flex-wrap justify-center gap-3">
            {seatMap.tiers.map((tier) => (
              <div
                key={tier.id}
                className="inline-flex items-center gap-2 rounded-xl border border-zinc-800 bg-zinc-950/80 px-3.5 py-2 text-xs"
              >
                <span
                  className="h-2.5 w-2.5 rounded-full"
                  style={{ backgroundColor: tier.colorHex }}
                />
                <span className="font-semibold text-zinc-200">{tier.name}</span>
                <span className="text-zinc-400">•</span>
                <span className="font-bold text-white">{formatVnd(tier.price)}</span>
              </div>
            ))}
          </div>

          {/* Seat Rows */}
          <div className="space-y-4">
            {groupedRows.map(([rowLabel, seats]) => {
              const tierName = seats[0]?.tierName;
              const tierColor = seats[0]?.colorHex || '#8B5CF6';
              return (
                <div
                  key={rowLabel}
                  className="flex flex-col sm:flex-row sm:items-center gap-3 rounded-2xl border border-zinc-800/60 bg-zinc-950/60 p-4"
                >
                  <div className="flex items-center gap-2.5 sm:w-32 shrink-0">
                    <span
                      className="flex h-8 w-8 items-center justify-center rounded-lg text-xs font-bold text-white"
                      style={{ backgroundColor: `${tierColor}33`, border: `1px solid ${tierColor}` }}
                    >
                      {rowLabel}
                    </span>
                    <div className="leading-tight">
                      <p className="text-xs font-semibold text-zinc-200">{tierName}</p>
                      <p className="text-[11px] text-zinc-500">{formatVnd(seats[0]?.price)}</p>
                    </div>
                  </div>

                  <div className="flex flex-wrap gap-2.5 flex-1 justify-start sm:justify-center">
                    {seats.map((seat) => {
                      const isMine =
                        seat.status === 'LOCKED' && Boolean(user && seat.lockedByUserId === user.id);
                      const isLockedByOther = seat.status === 'LOCKED' && !isMine;
                      const isSold = seat.status === 'SOLD' || seat.status === 'BLOCKED';

                      let seatStyle =
                        'border-emerald-500/60 bg-emerald-500/15 text-emerald-200 hover:bg-emerald-500/30 hover:scale-105 cursor-pointer';
                      if (isMine) {
                        seatStyle =
                          'border-violet-400 bg-violet-600 text-white shadow-lg shadow-violet-600/40 scale-105 cursor-pointer';
                      } else if (isLockedByOther) {
                        seatStyle =
                          'border-amber-500/50 bg-amber-500/20 text-amber-200 cursor-not-allowed';
                      } else if (isSold) {
                        seatStyle =
                          'border-zinc-800 bg-zinc-900 text-zinc-600 cursor-not-allowed line-through';
                      }

                      return (
                        <button
                          key={seat.id}
                          type="button"
                          disabled={
                            isSold ||
                            isLockedByOther ||
                            holdMutation.isPending ||
                            releaseMutation.isPending
                          }
                          onClick={() => handleSeatClick(seat)}
                          title={`${seat.seatCode} • ${seat.tierName} • ${formatVnd(seat.price)}`}
                          className={`flex h-12 w-14 flex-col items-center justify-center rounded-xl border text-xs font-bold transition-all ${seatStyle}`}
                        >
                          <span>{seat.seatCode}</span>
                        </button>
                      );
                    })}
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Right: Sticky Hold Summary & Countdown */}
        <aside className="lg:col-span-4 lg:sticky lg:top-24 rounded-3xl border border-zinc-800 bg-zinc-900/80 p-6 shadow-2xl">
          <div className="flex items-center justify-between border-b border-zinc-800 pb-4">
            <h3 className="text-base font-bold text-white">Ghế đang giữ</h3>
            {myHeldSeats.length > 0 && (
              <div className="inline-flex items-center gap-1.5 rounded-full bg-amber-500/15 border border-amber-500/30 px-3 py-1 text-xs font-bold text-amber-300">
                <Clock className="h-3.5 w-3.5" />
                {formatCountdown(countdownSeconds)}
              </div>
            )}
          </div>

          {myHeldSeats.length === 0 ? (
            <div className="py-10 text-center">
              <p className="text-sm font-medium text-zinc-300">Chưa có ghế nào được chọn</p>
              <p className="mt-1 text-xs text-zinc-500">
                Nhấn vào các ghế màu xanh trên sơ đồ để giữ chỗ tức thì trong 05:00.
              </p>
            </div>
          ) : (
            <>
              <div className="mt-4 space-y-2.5 max-h-64 overflow-y-auto pr-1">
                {myHeldSeats.map((seat) => (
                  <div
                    key={seat.id}
                    className="flex items-center justify-between rounded-xl border border-violet-500/25 bg-violet-500/10 px-3.5 py-2.5"
                  >
                    <div>
                      <p className="text-sm font-bold text-white">Ghế {seat.seatCode}</p>
                      <p className="text-[11px] text-zinc-400">{seat.tierName}</p>
                    </div>
                    <div className="flex items-center gap-2.5">
                      <span className="text-sm font-semibold text-violet-200">
                        {formatVnd(seat.price)}
                      </span>
                      <button
                        type="button"
                        onClick={() => releaseMutation.mutate([seat.seatCode])}
                        className="text-zinc-400 hover:text-rose-400 transition-colors"
                        title="Bỏ chọn ghế"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>

              <div className="mt-5 border-t border-zinc-800 pt-4 space-y-2">
                <div className="flex items-center justify-between text-xs text-zinc-400">
                  <span>Số lượng vé</span>
                  <span className="font-semibold text-zinc-200">{myHeldSeats.length} vé</span>
                </div>
                <div className="flex items-center justify-between text-base font-bold text-white">
                  <span>Tổng thanh toán</span>
                  <span className="text-violet-300">{formatVnd(totalSelectedAmount)}</span>
                </div>
              </div>

              <button
                type="button"
                onClick={handleProceedCheckout}
                className="mt-5 flex w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-violet-600 to-fuchsia-600 py-3.5 text-sm font-bold text-white shadow-lg shadow-violet-600/25 hover:brightness-110 transition-all"
              >
                Tiếp tục thanh toán
                <ArrowRight className="h-4 w-4" />
              </button>
            </>
          )}

          <div className="mt-5 flex items-start gap-2 rounded-xl bg-zinc-950/70 p-3 text-[11px] text-zinc-400 border border-zinc-800/70">
            <ShieldCheck className="h-4 w-4 text-emerald-400 shrink-0 mt-0.5" />
            <span>
              Ghế được bảo vệ bằng khóa phân tán Redisson. Nếu có lỗi xuất vé, tiền sẽ tự động hoàn
              100% vào Ví nội bộ.
            </span>
          </div>
        </aside>
      </div>
    </div>
  );
}
