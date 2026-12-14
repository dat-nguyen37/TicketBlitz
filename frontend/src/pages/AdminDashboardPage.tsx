import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  BarChart3,
  Check,
  Clock,
  DollarSign,
  Plus,
  RefreshCw,
  ShoppingBag,
  X,
} from 'lucide-react';
import { Pagination } from '../components/Pagination';
import { useToast } from '../context/ToastContext';
import { apiRequest } from '../lib/apiClient';
import { CATEGORY_LABELS, formatDateTime, formatVnd } from '../lib/format';
import type {
  AnalyticsSummary,
  EventCategory,
  EventDetail,
  EventSummary,
  PageResponse,
  WithdrawalRequestItem,
  WithdrawalStatus,
} from '../types/api';

export function AdminDashboardPage() {
  const queryClient = useQueryClient();
  const { showToast } = useToast();

  const [tab, setTab] = useState<'withdrawals' | 'events'>('withdrawals');
  const [wdStatus, setWdStatus] = useState<WithdrawalStatus | ''>('PENDING');
  const [wdPage, setWdPage] = useState(0);
  const [eventPage, setEventPage] = useState(0);

  // Price editing modal state
  const [editingEventId, setEditingEventId] = useState<string | null>(null);
  const [tierPrices, setTierPrices] = useState<Record<string, string>>({});

  // Create event modal state
  const [createOpen, setCreateOpen] = useState(false);
  const [newTitle, setNewTitle] = useState('');
  const [newVenue, setNewVenue] = useState('');
  const [newCity, setNewCity] = useState('Ho Chi Minh City');
  const [newCategory, setNewCategory] = useState<EventCategory>('CONCERT');
  const [newVipPrice, setNewVipPrice] = useState('2000000');
  const [newStdPrice, setNewStdPrice] = useState('900000');

  const { data: summary } = useQuery({
    queryKey: ['admin-analytics'],
    queryFn: () => apiRequest<AnalyticsSummary>('/api/admin/analytics/summary'),
  });

  const { data: withdrawals } = useQuery({
    queryKey: ['admin-withdrawals', wdStatus, wdPage],
    queryFn: () => {
      const params = new URLSearchParams({ page: String(wdPage), size: '10' });
      if (wdStatus) params.set('status', wdStatus);
      return apiRequest<PageResponse<WithdrawalRequestItem>>(
        `/api/admin/withdrawals?${params.toString()}`
      );
    },
    enabled: tab === 'withdrawals',
  });

  const { data: eventsData } = useQuery({
    queryKey: ['admin-events', eventPage],
    queryFn: () =>
      apiRequest<PageResponse<EventSummary>>(`/api/events?page=${eventPage}&size=8`),
    enabled: tab === 'events',
  });

  const { data: editingEvent } = useQuery({
    queryKey: ['event-detail', editingEventId],
    queryFn: () => apiRequest<EventDetail>(`/api/events/${editingEventId}`),
    enabled: Boolean(editingEventId),
  });

  const reviewWithdrawal = useMutation({
    mutationFn: ({ id, action, note }: { id: string; action: 'approve' | 'reject'; note: string }) =>
      apiRequest(`/api/admin/withdrawals/${id}/${action}`, {
        method: 'POST',
        body: JSON.stringify({ adminNote: note }),
      }),
    onSuccess: (_res, vars) => {
      void queryClient.invalidateQueries({ queryKey: ['admin-withdrawals'] });
      void queryClient.invalidateQueries({ queryKey: ['admin-analytics'] });
      showToast(
        vars.action === 'approve' ? 'Đã duyệt rút tiền' : 'Đã từ chối rút tiền',
        vars.action === 'approve'
          ? 'Yêu cầu rút tiền đã được xác nhận.'
          : 'Tiền đã được hoàn lại vào ví người dùng.',
        vars.action === 'approve' ? 'success' : 'info'
      );
    },
    onError: (err) => {
      showToast('Thao tác thất bại', err instanceof Error ? err.message : 'Thử lại sau.', 'error');
    },
  });

  const syncCacheMutation = useMutation({
    mutationFn: (eventId: string) =>
      apiRequest(`/api/admin/events/${eventId}/seats/sync-cache`, { method: 'POST' }),
    onSuccess: () => {
      showToast('Đã đồng bộ Redis', 'Sơ đồ ghế đã được nạp lại lên Redis Hash.', 'success');
    },
    onError: (err) => {
      showToast('Lỗi đồng bộ', err instanceof Error ? err.message : 'Thử lại sau.', 'error');
    },
  });

  const updateTierPriceMutation = useMutation({
    mutationFn: ({ eventId, tierId, price }: { eventId: string; tierId: string; price: number }) =>
      apiRequest(`/api/admin/events/${eventId}/tiers/${tierId}/price`, {
        method: 'PATCH',
        body: JSON.stringify({ price }),
      }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['event-detail', editingEventId] });
      void queryClient.invalidateQueries({ queryKey: ['admin-events'] });
      showToast('Cập nhật giá thành công', 'Giá hạng vé mới đã có hiệu lực.', 'success');
    },
    onError: (err) => {
      showToast(
        'Bị chặn bởi Redis Hold Guard',
        err instanceof Error
          ? err.message
          : 'Không thể sửa giá khi đang có khách giữ ghế thuộc hạng vé này.',
        'error'
      );
    },
  });

  const createEventMutation = useMutation({
    mutationFn: () => {
      const start = new Date(Date.now() + 14 * 86400 * 1000);
      const end = new Date(start.getTime() + 3 * 3600 * 1000);
      return apiRequest<EventDetail>('/api/admin/events', {
        method: 'POST',
        body: JSON.stringify({
          title: newTitle,
          description: `${newTitle} — Sự kiện trực tiếp đẳng cấp tại ${newVenue}, ${newCity}.`,
          category: newCategory,
          status: 'PUBLISHED',
          venue: newVenue,
          city: newCity,
          bannerUrl: `https://picsum.photos/seed/${encodeURIComponent(newTitle)}/1200/600`,
          organizer: 'TicketBlitz Official',
          startTime: start.toISOString(),
          endTime: end.toISOString(),
          tiers: [
            {
              name: 'VIP',
              price: Number(newVipPrice),
              colorHex: '#F59E0B',
              rowLabel: 'A',
              seatCount: 4,
            },
            {
              name: 'Standard',
              price: Number(newStdPrice),
              colorHex: '#3B82F6',
              rowLabel: 'B',
              seatCount: 6,
            },
          ],
        }),
      });
    },
    onSuccess: () => {
      setCreateOpen(false);
      setNewTitle('');
      setNewVenue('');
      void queryClient.invalidateQueries({ queryKey: ['admin-events'] });
      void queryClient.invalidateQueries({ queryKey: ['events'] });
      showToast('Tạo sự kiện thành công', 'Sự kiện mới và sơ đồ ghế đã được nạp lên Redis.', 'success');
    },
    onError: (err) => {
      showToast('Tạo sự kiện thất bại', err instanceof Error ? err.message : 'Thử lại sau.', 'error');
    },
  });

  const handleCreateEvent = (e: React.FormEvent) => {
    e.preventDefault();
    createEventMutation.mutate();
  };

  return (
    <div className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-8">
        <div>
          <h1 className="text-2xl sm:text-3xl font-extrabold text-white">Bảng điều khiển Quản trị</h1>
          <p className="mt-1 text-sm text-zinc-400">
            Theo dõi doanh thu, quản lý sự kiện/ghế an toàn với Redis Guard và duyệt rút tiền
          </p>
        </div>

        <button
          type="button"
          onClick={() => setCreateOpen(true)}
          className="inline-flex items-center gap-2 rounded-xl bg-gradient-to-r from-violet-600 to-fuchsia-600 px-5 py-2.5 text-sm font-semibold text-white shadow-lg shadow-violet-600/25 hover:brightness-110"
        >
          <Plus className="h-4 w-4" />
          Tạo sự kiện mới
        </button>
      </div>

      {/* KPI Summary Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5 mb-8">
        <div className="rounded-2xl border border-zinc-800 bg-zinc-900/70 p-5">
          <div className="flex items-center justify-between text-xs text-zinc-400">
            <span>Tổng doanh thu</span>
            <DollarSign className="h-4 w-4 text-emerald-400" />
          </div>
          <p className="mt-2 text-2xl font-extrabold text-white">
            {formatVnd(summary?.totalRevenue)}
          </p>
        </div>
        <div className="rounded-2xl border border-zinc-800 bg-zinc-900/70 p-5">
          <div className="flex items-center justify-between text-xs text-zinc-400">
            <span>Đơn đã thanh toán</span>
            <ShoppingBag className="h-4 w-4 text-violet-400" />
          </div>
          <p className="mt-2 text-2xl font-extrabold text-white">
            {summary?.paidOrders ?? 0}{' '}
            <span className="text-xs font-normal text-zinc-500">
              / {summary?.totalOrders ?? 0} đơn
            </span>
          </p>
        </div>
        <div className="rounded-2xl border border-zinc-800 bg-zinc-900/70 p-5">
          <div className="flex items-center justify-between text-xs text-zinc-400">
            <span>Đơn hoàn tiền tự động</span>
            <BarChart3 className="h-4 w-4 text-amber-400" />
          </div>
          <p className="mt-2 text-2xl font-extrabold text-white">
            {summary?.refundedOrders ?? 0}
          </p>
        </div>
        <div className="rounded-2xl border border-zinc-800 bg-zinc-900/70 p-5">
          <div className="flex items-center justify-between text-xs text-zinc-400">
            <span>Rút tiền chờ duyệt</span>
            <Clock className="h-4 w-4 text-fuchsia-400" />
          </div>
          <p className="mt-2 text-2xl font-extrabold text-amber-300">
            {summary?.pendingWithdrawals ?? 0}
          </p>
        </div>
      </div>

      {/* Tabs */}
      <div className="mb-6 flex items-center gap-2 border-b border-zinc-800 pb-4">
        <button
          type="button"
          onClick={() => setTab('withdrawals')}
          className={`rounded-xl px-4 py-2 text-xs font-semibold transition-all ${
            tab === 'withdrawals'
              ? 'bg-violet-600 text-white'
              : 'bg-zinc-900 text-zinc-400 hover:text-white'
          }`}
        >
          Duyệt yêu cầu rút tiền
        </button>
        <button
          type="button"
          onClick={() => setTab('events')}
          className={`rounded-xl px-4 py-2 text-xs font-semibold transition-all ${
            tab === 'events'
              ? 'bg-violet-600 text-white'
              : 'bg-zinc-900 text-zinc-400 hover:text-white'
          }`}
        >
          Quản lý Sự kiện &amp; Giá vé
        </button>
      </div>

      {tab === 'withdrawals' ? (
        <div className="rounded-3xl border border-zinc-800 bg-zinc-900/60 p-6">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-base font-bold text-white">Danh sách yêu cầu rút tiền</h2>
            <select
              value={wdStatus}
              onChange={(e) => {
                setWdStatus(e.target.value as WithdrawalStatus | '');
                setWdPage(0);
              }}
              className="rounded-xl border border-zinc-800 bg-zinc-950 px-3 py-1.5 text-xs text-zinc-200"
            >
              <option value="PENDING">Đang chờ duyệt</option>
              <option value="APPROVED">Đã duyệt</option>
              <option value="REJECTED">Đã từ chối</option>
              <option value="">Tất cả</option>
            </select>
          </div>

          {!withdrawals?.items?.length ? (
            <p className="py-10 text-center text-xs text-zinc-500">
              Không có yêu cầu rút tiền nào trong mục này.
            </p>
          ) : (
            <>
              <div className="space-y-3">
                {withdrawals.items.map((item) => (
                  <div
                    key={item.id}
                    className="flex flex-col md:flex-row md:items-center justify-between gap-4 rounded-2xl border border-zinc-800 bg-zinc-950/70 p-4"
                  >
                    <div className="text-xs">
                      <p className="text-sm font-bold text-white">
                        {formatVnd(item.amount)} — {item.bankName}
                      </p>
                      <p className="mt-0.5 text-zinc-300">
                        STK: <span className="font-mono">{item.bankAccountNumber}</span> •{' '}
                        {item.bankAccountName}
                      </p>
                      <p className="mt-0.5 text-zinc-500">{formatDateTime(item.createdAt)}</p>
                    </div>

                    <div className="flex items-center gap-2">
                      {item.status === 'PENDING' ? (
                        <>
                          <button
                            type="button"
                            disabled={reviewWithdrawal.isPending}
                            onClick={() =>
                              reviewWithdrawal.mutate({
                                id: item.id,
                                action: 'approve',
                                note: 'Đã chuyển khoản thành công',
                              })
                            }
                            className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-emerald-500"
                          >
                            <Check className="h-3.5 w-3.5" />
                            Duyệt
                          </button>
                          <button
                            type="button"
                            disabled={reviewWithdrawal.isPending}
                            onClick={() =>
                              reviewWithdrawal.mutate({
                                id: item.id,
                                action: 'reject',
                                note: 'Thông tin tài khoản không khớp',
                              })
                            }
                            className="inline-flex items-center gap-1.5 rounded-xl border border-rose-500/40 bg-rose-500/15 px-3.5 py-2 text-xs font-semibold text-rose-300 hover:bg-rose-500/25"
                          >
                            <X className="h-3.5 w-3.5" />
                            Từ chối
                          </button>
                        </>
                      ) : (
                        <span className="rounded-full bg-zinc-800 px-3 py-1 text-xs font-semibold text-zinc-300">
                          {item.status}
                        </span>
                      )}
                    </div>
                  </div>
                ))}
              </div>

              <Pagination
                page={withdrawals.page}
                totalPages={withdrawals.totalPages}
                totalElements={withdrawals.totalElements}
                onPageChange={setWdPage}
              />
            </>
          )}
        </div>
      ) : (
        <div className="rounded-3xl border border-zinc-800 bg-zinc-900/60 p-6">
          <div className="space-y-3">
            {eventsData?.items?.map((ev) => (
              <div
                key={ev.id}
                className="flex flex-col md:flex-row md:items-center justify-between gap-4 rounded-2xl border border-zinc-800 bg-zinc-950/70 p-4"
              >
                <div>
                  <div className="flex items-center gap-2">
                    <span className="rounded-full bg-violet-500/15 px-2.5 py-0.5 text-[10px] font-bold text-violet-300">
                      {CATEGORY_LABELS[ev.category]}
                    </span>
                    <span className="text-xs text-zinc-500">{ev.city}</span>
                  </div>
                  <p className="mt-1 text-sm font-bold text-white">{ev.title}</p>
                  <p className="text-xs text-zinc-400">
                    Còn {ev.availableSeats}/{ev.totalSeats} ghế • Giá từ {formatVnd(ev.minPrice)}
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      setEditingEventId(ev.id);
                      setTierPrices({});
                    }}
                    className="rounded-xl border border-violet-500/40 bg-violet-500/10 px-3.5 py-2 text-xs font-semibold text-violet-300 hover:bg-violet-500/20"
                  >
                    Chỉnh giá hạng vé
                  </button>
                  <button
                    type="button"
                    onClick={() => syncCacheMutation.mutate(ev.id)}
                    className="inline-flex items-center gap-1.5 rounded-xl border border-zinc-700 bg-zinc-900 px-3.5 py-2 text-xs font-semibold text-zinc-300 hover:text-white"
                  >
                    <RefreshCw className="h-3.5 w-3.5" />
                    Đồng bộ Redis
                  </button>
                </div>
              </div>
            ))}
          </div>

          {eventsData && (
            <Pagination
              page={eventsData.page}
              totalPages={eventsData.totalPages}
              totalElements={eventsData.totalElements}
              onPageChange={setEventPage}
            />
          )}
        </div>
      )}

      {/* Edit Tier Price Modal (Protected by Redis Hold Guard) */}
      {editingEventId && editingEvent && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm"
          onClick={() => setEditingEventId(null)}
        >
          <div
            className="w-full max-w-md rounded-3xl border border-zinc-800 bg-zinc-900 p-6 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-base font-bold text-white">Cập nhật giá hạng vé</h3>
              <button
                type="button"
                onClick={() => setEditingEventId(null)}
                className="text-zinc-400 hover:text-white"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <p className="text-xs text-zinc-400 mb-4">{editingEvent.title}</p>

            <div className="space-y-3">
              {editingEvent.seatTiers.map((tier) => (
                <div
                  key={tier.id}
                  className="flex items-center justify-between gap-3 rounded-xl border border-zinc-800 bg-zinc-950 p-3"
                >
                  <div>
                    <p className="text-xs font-bold text-white">{tier.name}</p>
                    <p className="text-[11px] text-zinc-500">Hiện tại: {formatVnd(tier.price)}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <input
                      type="number"
                      min={0}
                      step={50000}
                      value={tierPrices[tier.id] ?? String(tier.price)}
                      onChange={(e) =>
                        setTierPrices((prev) => ({ ...prev, [tier.id]: e.target.value }))
                      }
                      className="w-28 rounded-lg border border-zinc-800 bg-zinc-900 px-2.5 py-1.5 text-xs text-white"
                    />
                    <button
                      type="button"
                      disabled={updateTierPriceMutation.isPending}
                      onClick={() =>
                        updateTierPriceMutation.mutate({
                          eventId: editingEvent.id,
                          tierId: tier.id,
                          price: Number(tierPrices[tier.id] ?? tier.price),
                        })
                      }
                      className="rounded-lg bg-violet-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-violet-500"
                    >
                      Lưu
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Create Event Modal */}
      {createOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm"
          onClick={() => setCreateOpen(false)}
        >
          <div
            className="w-full max-w-md rounded-3xl border border-zinc-800 bg-zinc-900 p-6 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-base font-bold text-white">Tạo sự kiện mới</h3>
              <button
                type="button"
                onClick={() => setCreateOpen(false)}
                className="text-zinc-400 hover:text-white"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <form onSubmit={handleCreateEvent} className="space-y-3.5 text-xs">
              <div>
                <label className="mb-1 block text-zinc-300">Tên sự kiện</label>
                <input
                  type="text"
                  required
                  value={newTitle}
                  onChange={(e) => setNewTitle(e.target.value)}
                  placeholder="Midnight Symphony Live 2027"
                  className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3.5 py-2.5 text-sm text-white"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-zinc-300">Danh mục</label>
                  <select
                    value={newCategory}
                    onChange={(e) => setNewCategory(e.target.value as EventCategory)}
                    className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3 py-2.5 text-sm text-white"
                  >
                    {Object.entries(CATEGORY_LABELS).map(([k, label]) => (
                      <option key={k} value={k}>
                        {label}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-zinc-300">Thành phố</label>
                  <input
                    type="text"
                    required
                    value={newCity}
                    onChange={(e) => setNewCity(e.target.value)}
                    className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3.5 py-2.5 text-sm text-white"
                  />
                </div>
              </div>
              <div>
                <label className="mb-1 block text-zinc-300">Địa điểm tổ chức</label>
                <input
                  type="text"
                  required
                  value={newVenue}
                  onChange={(e) => setNewVenue(e.target.value)}
                  placeholder="Nhà hát Hòa Bình"
                  className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3.5 py-2.5 text-sm text-white"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-zinc-300">Giá VIP (4 ghế)</label>
                  <input
                    type="number"
                    min={0}
                    required
                    value={newVipPrice}
                    onChange={(e) => setNewVipPrice(e.target.value)}
                    className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3 py-2 text-sm text-white"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-zinc-300">Giá Standard (6 ghế)</label>
                  <input
                    type="number"
                    min={0}
                    required
                    value={newStdPrice}
                    onChange={(e) => setNewStdPrice(e.target.value)}
                    className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3 py-2 text-sm text-white"
                  />
                </div>
              </div>
              <button
                type="submit"
                disabled={createEventMutation.isPending}
                className="mt-2 w-full rounded-xl bg-gradient-to-r from-violet-600 to-fuchsia-600 py-3 text-sm font-semibold text-white"
              >
                {createEventMutation.isPending ? 'Đang tạo...' : 'Xuất bản sự kiện'}
              </button>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
