import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Calendar, MapPin, QrCode, Receipt, Ticket, X } from 'lucide-react';
import { Pagination } from '../components/Pagination';
import { apiRequest } from '../lib/apiClient';
import { formatDateTime, formatVnd } from '../lib/format';
import type { ETicket, OrderResponse, PageResponse } from '../types/api';

export function MyTicketsPage() {
  const [tab, setTab] = useState<'tickets' | 'orders'>('tickets');
  const [ticketPage, setTicketPage] = useState(0);
  const [orderPage, setOrderPage] = useState(0);
  const [selectedTicket, setSelectedTicket] = useState<ETicket | null>(null);

  const { data: ticketsData, isLoading: loadingTickets } = useQuery({
    queryKey: ['my-tickets', ticketPage],
    queryFn: () =>
      apiRequest<PageResponse<ETicket>>(`/api/my-tickets?page=${ticketPage}&size=6`),
    enabled: tab === 'tickets',
  });

  const { data: ordersData, isLoading: loadingOrders } = useQuery({
    queryKey: ['orders', orderPage],
    queryFn: () =>
      apiRequest<PageResponse<OrderResponse>>(`/api/orders?page=${orderPage}&size=8`),
    enabled: tab === 'orders',
  });

  return (
    <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6 lg:px-8">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-8">
        <div>
          <h1 className="text-2xl sm:text-3xl font-extrabold text-white">Vé của tôi</h1>
          <p className="mt-1 text-sm text-zinc-400">
            Quản lý vé điện tử QR check-in và lịch sử đơn hàng của bạn
          </p>
        </div>

        <div className="inline-flex rounded-xl border border-zinc-800 bg-zinc-900 p-1">
          <button
            type="button"
            onClick={() => setTab('tickets')}
            className={`inline-flex items-center gap-2 rounded-lg px-4 py-2 text-xs font-semibold transition-all ${
              tab === 'tickets'
                ? 'bg-violet-600 text-white'
                : 'text-zinc-400 hover:text-zinc-200'
            }`}
          >
            <Ticket className="h-4 w-4" />
            Vé điện tử QR
          </button>
          <button
            type="button"
            onClick={() => setTab('orders')}
            className={`inline-flex items-center gap-2 rounded-lg px-4 py-2 text-xs font-semibold transition-all ${
              tab === 'orders'
                ? 'bg-violet-600 text-white'
                : 'text-zinc-400 hover:text-zinc-200'
            }`}
          >
            <Receipt className="h-4 w-4" />
            Lịch sử đơn hàng
          </button>
        </div>
      </div>

      {tab === 'tickets' ? (
        loadingTickets ? (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            {Array.from({ length: 4 }).map((_, i) => (
              <div
                key={i}
                className="h-52 animate-pulse rounded-2xl border border-zinc-800 bg-zinc-900/60"
              />
            ))}
          </div>
        ) : !ticketsData?.items?.length ? (
          <div className="rounded-3xl border border-zinc-800 bg-zinc-900/50 p-14 text-center">
            <QrCode className="mx-auto h-12 w-12 text-zinc-600" />
            <p className="mt-3 text-base font-semibold text-zinc-200">Bạn chưa có vé điện tử nào</p>
            <p className="mt-1 text-xs text-zinc-500">
              Khám phá các sự kiện đang mở bán và đặt chỗ ngay hôm nay.
            </p>
            <Link
              to="/"
              className="mt-5 inline-flex rounded-xl bg-violet-600 px-5 py-2.5 text-xs font-semibold text-white hover:bg-violet-500"
            >
              Khám phá sự kiện
            </Link>
          </div>
        ) : (
          <>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              {ticketsData.items.map((ticket) => (
                <div
                  key={ticket._id}
                  className="flex flex-col sm:flex-row overflow-hidden rounded-3xl border border-zinc-800 bg-zinc-900/70 shadow-xl hover:border-violet-500/40 transition-all"
                >
                  <div className="flex-1 p-5 flex flex-col justify-between">
                    <div>
                      <div className="flex items-center justify-between gap-2">
                        <span className="rounded-full bg-emerald-500/15 border border-emerald-500/30 px-2.5 py-0.5 text-[11px] font-bold text-emerald-300">
                          {ticket.status === 'VALID' ? 'Hợp lệ' : ticket.status}
                        </span>
                        <span className="font-mono text-[11px] text-zinc-400">
                          {ticket.ticketCode}
                        </span>
                      </div>
                      <h3 className="mt-3 text-base font-bold text-white line-clamp-2">
                        {ticket.eventName}
                      </h3>
                      <div className="mt-3 space-y-1.5 text-xs text-zinc-400">
                        <p className="flex items-center gap-2">
                          <Calendar className="h-3.5 w-3.5 text-violet-400 shrink-0" />
                          {formatDateTime(ticket.eventStartTime)}
                        </p>
                        <p className="flex items-center gap-2">
                          <MapPin className="h-3.5 w-3.5 text-fuchsia-400 shrink-0" />
                          <span className="truncate">{ticket.venue}</span>
                        </p>
                      </div>
                    </div>

                    <div className="mt-4 pt-3 border-t border-dashed border-zinc-800 flex items-center justify-between">
                      <div>
                        <p className="text-[10px] uppercase tracking-wider text-zinc-500">Ghế / Hạng</p>
                        <p className="text-sm font-bold text-violet-300">
                          {ticket.seatCode} • {ticket.tierName}
                        </p>
                      </div>
                      <p className="text-sm font-bold text-white">{formatVnd(ticket.price)}</p>
                    </div>
                  </div>

                  <button
                    type="button"
                    onClick={() => setSelectedTicket(ticket)}
                    className="flex flex-col items-center justify-center bg-zinc-950/90 border-t sm:border-t-0 sm:border-l border-dashed border-zinc-800 p-5 sm:w-44 hover:bg-zinc-900 transition-colors"
                  >
                    <div className="rounded-xl bg-white p-2">
                      <img
                        src={ticket.qrCodeDataUrl}
                        alt={ticket.ticketCode}
                        className="h-28 w-28 object-contain"
                      />
                    </div>
                    <span className="mt-2 text-[11px] font-medium text-violet-400">
                      Phóng to QR
                    </span>
                  </button>
                </div>
              ))}
            </div>

            <Pagination
              page={ticketsData.page}
              totalPages={ticketsData.totalPages}
              totalElements={ticketsData.totalElements}
              onPageChange={setTicketPage}
            />
          </>
        )
      ) : loadingOrders ? (
        <div className="space-y-3">
          {Array.from({ length: 4 }).map((_, i) => (
            <div key={i} className="h-24 animate-pulse rounded-2xl bg-zinc-900/60" />
          ))}
        </div>
      ) : !ordersData?.items?.length ? (
        <div className="rounded-3xl border border-zinc-800 bg-zinc-900/50 p-14 text-center">
          <Receipt className="mx-auto h-12 w-12 text-zinc-600" />
          <p className="mt-3 text-base font-semibold text-zinc-200">Chưa có đơn hàng nào</p>
        </div>
      ) : (
        <>
          <div className="space-y-3">
            {ordersData.items.map((order) => (
              <div
                key={order.id}
                className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 rounded-2xl border border-zinc-800 bg-zinc-900/70 p-5"
              >
                <div>
                  <div className="flex flex-wrap items-center gap-2.5">
                    <span className="font-mono text-xs font-bold text-violet-300">
                      #{order.orderCode}
                    </span>
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold border ${
                        order.status === 'ISSUED' || order.status === 'PAID'
                          ? 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30'
                          : order.status === 'REFUNDED'
                            ? 'bg-amber-500/15 text-amber-300 border-amber-500/30'
                            : 'bg-zinc-800 text-zinc-300 border-zinc-700'
                      }`}
                    >
                      {order.status}
                    </span>
                    <span className="text-[11px] text-zinc-500">
                      {formatDateTime(order.createdAt)}
                    </span>
                  </div>
                  <p className="mt-1.5 text-sm font-bold text-white">{order.eventName}</p>
                  <p className="mt-0.5 text-xs text-zinc-400">
                    Ghế: {order.items.map((i) => `${i.seatCode} (${i.tierName})`).join(', ')}
                  </p>
                </div>

                <div className="text-left sm:text-right">
                  <p className="text-base font-extrabold text-white">
                    {formatVnd(order.totalAmount)}
                  </p>
                  <p className="text-[11px] text-zinc-400 mt-0.5">
                    {order.paymentMethod === 'INTERNAL_WALLET' ? 'Ví nội bộ' : 'SePay VietQR'}
                  </p>
                </div>
              </div>
            ))}
          </div>

          <Pagination
            page={ordersData.page}
            totalPages={ordersData.totalPages}
            totalElements={ordersData.totalElements}
            onPageChange={setOrderPage}
          />
        </>
      )}

      {/* Fullscreen QR Check-in Modal */}
      {selectedTicket && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm"
          onClick={() => setSelectedTicket(null)}
        >
          <div
            className="relative w-full max-w-sm rounded-3xl border border-zinc-800 bg-zinc-900 p-6 text-center shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <button
              type="button"
              onClick={() => setSelectedTicket(null)}
              className="absolute right-4 top-4 rounded-lg p-1.5 text-zinc-400 hover:bg-zinc-800 hover:text-white"
            >
              <X className="h-5 w-5" />
            </button>
            <p className="text-xs font-semibold uppercase tracking-widest text-violet-400">
              Mã QR Check-in
            </p>
            <h3 className="mt-1 text-lg font-bold text-white">{selectedTicket.eventName}</h3>
            <p className="mt-1 text-xs text-zinc-400">
              Ghế <strong className="text-white">{selectedTicket.seatCode}</strong> •{' '}
              {selectedTicket.tierName}
            </p>
            <div className="mx-auto my-5 inline-block rounded-2xl bg-white p-4">
              <img
                src={selectedTicket.qrCodeDataUrl}
                alt={selectedTicket.ticketCode}
                className="h-60 w-60 object-contain"
              />
            </div>
            <p className="font-mono text-sm font-bold text-emerald-300">
              {selectedTicket.ticketCode}
            </p>
            <p className="mt-1 text-[11px] text-zinc-500">
              Xuất trình mã này tại cổng soát vé sự kiện
            </p>
          </div>
        </div>
      )}
    </div>
  );
}
