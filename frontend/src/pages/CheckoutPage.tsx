import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  CheckCircle2,
  Clock,
  Copy,
  QrCode,
  ShieldCheck,
  Ticket,
  Wallet,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { apiRequest } from '../lib/apiClient';
import { formatCountdown, formatDateTime, formatVnd } from '../lib/format';
import type { OrderResponse, PaymentMethod, WalletResponse } from '../types/api';

interface CheckoutLocationState {
  event: {
    id: string;
    title: string;
    venue: string;
    city: string;
    startTime: string;
    bannerUrl: string;
  };
  seats: Array<{
    seatCode: string;
    tierName: string;
    unitPrice: number;
  }>;
  countdownSeconds: number;
}

export function CheckoutPage() {
  const location = useLocation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { isAuthenticated } = useAuth();
  const { showToast } = useToast();

  const state = location.state as CheckoutLocationState | null;
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('SEPAY_QR');
  const [countdown, setCountdown] = useState(state?.countdownSeconds || 300);
  const [createdOrder, setCreatedOrder] = useState<OrderResponse | null>(null);

  const { data: wallet } = useQuery({
    queryKey: ['wallet'],
    queryFn: () => apiRequest<WalletResponse>('/api/wallet'),
    enabled: isAuthenticated,
  });

  useEffect(() => {
    if (!isAuthenticated) {
      navigate('/login', { replace: true });
    }
  }, [isAuthenticated, navigate]);

  useEffect(() => {
    if (countdown <= 0 || createdOrder?.status === 'PAID' || createdOrder?.status === 'ISSUED') {
      return;
    }
    const timer = window.setInterval(() => {
      setCountdown((prev) => Math.max(0, prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [countdown, createdOrder?.status]);

  const totalAmount = state?.seats.reduce((sum, s) => sum + s.unitPrice, 0) || 0;
  const walletBalance = wallet?.balance ?? 0;
  const walletEnough = walletBalance >= totalAmount;

  const createOrderMutation = useMutation({
    mutationFn: () => {
      if (!state) throw new Error('Không có thông tin đơn hàng');
      return apiRequest<OrderResponse>('/api/orders', {
        method: 'POST',
        body: JSON.stringify({
          eventId: state.event.id,
          eventName: state.event.title,
          eventVenue: `${state.event.venue}, ${state.event.city}`,
          eventStartTime: state.event.startTime,
          paymentMethod,
          items: state.seats,
        }),
      });
    },
    onSuccess: (order) => {
      setCreatedOrder(order);
      void queryClient.invalidateQueries({ queryKey: ['wallet'] });
      void queryClient.invalidateQueries({ queryKey: ['orders'] });
      if (order.status === 'PAID' || order.status === 'ISSUED') {
        showToast(
          'Thanh toán thành công',
          `Đơn hàng ${order.orderCode} đã thanh toán bằng Ví nội bộ. Hệ thống đang phát hành vé QR.`,
          'success'
        );
      } else {
        showToast(
          'Đã tạo mã VietQR',
          `Vui lòng quét mã QR hoặc chuyển khoản với nội dung TB${order.orderCode}.`,
          'info'
        );
      }
    },
    onError: (err) => {
      showToast(
        'Không thể tạo đơn hàng',
        err instanceof Error ? err.message : 'Vui lòng thử lại.',
        'error'
      );
    },
  });

  const sandboxConfirmMutation = useMutation({
    mutationFn: (orderId: string) =>
      apiRequest<OrderResponse>(`/api/payments/sepay/sandbox-confirm/${orderId}`, {
        method: 'POST',
      }),
    onSuccess: (order) => {
      setCreatedOrder(order);
      void queryClient.invalidateQueries({ queryKey: ['orders'] });
      void queryClient.invalidateQueries({ queryKey: ['my-tickets'] });
      showToast(
        'Xác nhận chuyển khoản thành công',
        `Đơn hàng ${order.orderCode} đã thanh toán. Vé điện tử QR sẽ xuất hiện trong vài giây.`,
        'success'
      );
    },
    onError: (err) => {
      showToast(
        'Xác nhận thất bại',
        err instanceof Error ? err.message : 'Vui lòng thử lại.',
        'error'
      );
    },
  });

  const copyText = (text: string, label: string) => {
    void navigator.clipboard.writeText(text);
    showToast('Đã sao chép', `Đã sao chép ${label}: ${text}`, 'info');
  };

  if (!state) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-20 text-center">
        <p className="text-lg font-semibold text-white">Không có phiên thanh toán đang mở</p>
        <p className="mt-2 text-sm text-zinc-400">
          Vui lòng chọn sự kiện và giữ ghế trên sơ đồ trước khi thanh toán.
        </p>
        <Link
          to="/"
          className="mt-6 inline-flex items-center gap-2 rounded-xl bg-violet-600 px-5 py-2.5 text-sm font-semibold text-white"
        >
          Khám phá sự kiện
        </Link>
      </div>
    );
  }

  const isCompleted =
    createdOrder?.status === 'PAID' || createdOrder?.status === 'ISSUED';

  return (
    <div className="mx-auto max-w-5xl px-4 py-8 sm:px-6 lg:px-8">
      <div className="mb-6 flex items-center justify-between">
        <Link
          to={`/events/${state.event.id}`}
          className="inline-flex items-center gap-2 text-xs font-medium text-zinc-400 hover:text-white"
        >
          <ArrowLeft className="h-4 w-4" />
          Quay lại sơ đồ ghế
        </Link>

        {!isCompleted && (
          <div className="inline-flex items-center gap-2 rounded-full border border-amber-500/30 bg-amber-500/15 px-3.5 py-1.5 text-xs font-bold text-amber-300">
            <Clock className="h-4 w-4" />
            Thời gian giữ chỗ: {formatCountdown(countdown)}
          </div>
        )}
      </div>

      <h1 className="text-2xl sm:text-3xl font-extrabold text-white mb-8">
        Thanh toán đơn hàng
      </h1>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
        {/* Left: Payment Methods or SePay VietQR / Success */}
        <div className="lg:col-span-7 space-y-6">
          {isCompleted && createdOrder ? (
            <div className="rounded-3xl border border-emerald-500/35 bg-emerald-500/10 p-8 text-center">
              <CheckCircle2 className="mx-auto h-14 w-14 text-emerald-400" />
              <h2 className="mt-4 text-2xl font-bold text-white">Thanh toán thành công!</h2>
              <p className="mt-2 text-sm text-zinc-300">
                Mã đơn hàng:{' '}
                <span className="font-mono font-bold text-emerald-300">
                  {createdOrder.orderCode}
                </span>
              </p>
              <p className="mt-2 text-xs text-zinc-400 max-w-md mx-auto leading-relaxed">
                Hệ thống đang hoàn tất phát hành vé điện tử QR và gửi thông báo thời gian thực đến
                tài khoản của bạn.
              </p>
              <div className="mt-6 flex flex-wrap justify-center gap-3">
                <Link
                  to="/my-tickets"
                  className="inline-flex items-center gap-2 rounded-xl bg-gradient-to-r from-violet-600 to-fuchsia-600 px-6 py-3 text-sm font-semibold text-white shadow-lg shadow-violet-600/25"
                >
                  <Ticket className="h-4 w-4" />
                  Xem Vé của tôi
                </Link>
                <Link
                  to="/"
                  className="rounded-xl border border-zinc-700 bg-zinc-900 px-6 py-3 text-sm font-semibold text-zinc-200 hover:bg-zinc-800"
                >
                  Về trang chủ
                </Link>
              </div>
            </div>
          ) : createdOrder && createdOrder.payment?.paymentMethod === 'SEPAY_QR' ? (
            <div className="rounded-3xl border border-zinc-800 bg-zinc-900/70 p-6 sm:p-8">
              <div className="flex items-center justify-between mb-5">
                <h2 className="text-lg font-bold text-white flex items-center gap-2">
                  <QrCode className="h-5 w-5 text-violet-400" />
                  Chuyển khoản SePay VietQR
                </h2>
                <span className="rounded-full bg-amber-500/15 border border-amber-500/30 px-3 py-1 text-xs font-semibold text-amber-300">
                  Chờ thanh toán
                </span>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-6 items-center">
                <div className="flex flex-col items-center rounded-2xl bg-white p-4">
                  {createdOrder.payment.qrUrl && (
                    <img
                      src={createdOrder.payment.qrUrl}
                      alt="VietQR SePay"
                      className="h-56 w-56 object-contain"
                    />
                  )}
                  <p className="mt-2 text-[11px] font-semibold text-zinc-700">
                    Quét bằng ứng dụng Ngân hàng hỗ trợ VietQR
                  </p>
                </div>

                <div className="space-y-3 text-xs">
                  <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-3">
                    <p className="text-zinc-500">Ngân hàng</p>
                    <p className="mt-0.5 text-sm font-bold text-white">
                      {createdOrder.payment.bankCode || 'MB Bank'}
                    </p>
                  </div>
                  <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-3 flex items-center justify-between">
                    <div>
                      <p className="text-zinc-500">Số tài khoản</p>
                      <p className="mt-0.5 text-sm font-mono font-bold text-white">
                        {createdOrder.payment.bankAccountNumber}
                      </p>
                      <p className="text-[11px] text-zinc-400">
                        {createdOrder.payment.bankAccountName}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() =>
                        copyText(createdOrder.payment?.bankAccountNumber || '', 'Số tài khoản')
                      }
                      className="rounded-lg border border-zinc-800 p-2 text-zinc-400 hover:text-white"
                    >
                      <Copy className="h-4 w-4" />
                    </button>
                  </div>
                  <div className="rounded-xl border border-violet-500/30 bg-violet-500/10 p-3 flex items-center justify-between">
                    <div>
                      <p className="text-violet-300">Nội dung chuyển khoản (bắt buộc)</p>
                      <p className="mt-0.5 text-base font-mono font-extrabold text-white">
                        {createdOrder.payment.transferContent}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() =>
                        copyText(createdOrder.payment?.transferContent || '', 'Nội dung CK')
                      }
                      className="rounded-lg border border-violet-500/40 bg-violet-500/20 p-2 text-violet-200 hover:bg-violet-500/30"
                    >
                      <Copy className="h-4 w-4" />
                    </button>
                  </div>
                  <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-3">
                    <p className="text-zinc-500">Số tiền chính xác</p>
                    <p className="mt-0.5 text-base font-bold text-emerald-400">
                      {formatVnd(createdOrder.totalAmount)}
                    </p>
                  </div>
                </div>
              </div>

              <div className="mt-6 border-t border-zinc-800 pt-5">
                <button
                  type="button"
                  disabled={sandboxConfirmMutation.isPending}
                  onClick={() => sandboxConfirmMutation.mutate(createdOrder.id)}
                  className="flex w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-emerald-600 to-teal-600 py-3.5 text-sm font-bold text-white shadow-lg shadow-emerald-600/25 hover:brightness-110 disabled:opacity-50 transition-all"
                >
                  <CheckCircle2 className="h-4 w-4" />
                  {sandboxConfirmMutation.isPending
                    ? 'Đang xác nhận giao dịch...'
                    : 'Xác nhận đã chuyển khoản (SePay Sandbox)'}
                </button>
              </div>
            </div>
          ) : (
            <div className="rounded-3xl border border-zinc-800 bg-zinc-900/70 p-6 sm:p-8">
              <h2 className="text-lg font-bold text-white mb-4">Chọn phương thức thanh toán</h2>

              <div className="space-y-3">
                <button
                  type="button"
                  onClick={() => setPaymentMethod('SEPAY_QR')}
                  className={`flex w-full items-start gap-4 rounded-2xl border p-4 text-left transition-all ${
                    paymentMethod === 'SEPAY_QR'
                      ? 'border-violet-500 bg-violet-500/10'
                      : 'border-zinc-800 bg-zinc-950/60 hover:border-zinc-700'
                  }`}
                >
                  <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-violet-500/20 text-violet-300">
                    <QrCode className="h-6 w-6" />
                  </div>
                  <div className="flex-1">
                    <p className="text-sm font-bold text-white">Chuyển khoản VietQR (SePay)</p>
                    <p className="mt-1 text-xs text-zinc-400">
                      Sinh mã QR động tự động đối soát theo nội dung đơn hàng. Không mất phí giao
                      dịch.
                    </p>
                  </div>
                </button>

                <button
                  type="button"
                  onClick={() => setPaymentMethod('INTERNAL_WALLET')}
                  className={`flex w-full items-start gap-4 rounded-2xl border p-4 text-left transition-all ${
                    paymentMethod === 'INTERNAL_WALLET'
                      ? 'border-violet-500 bg-violet-500/10'
                      : 'border-zinc-800 bg-zinc-950/60 hover:border-zinc-700'
                  }`}
                >
                  <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-emerald-500/20 text-emerald-300">
                    <Wallet className="h-6 w-6" />
                  </div>
                  <div className="flex-1">
                    <div className="flex items-center justify-between gap-2">
                      <p className="text-sm font-bold text-white">Số dư Ví nội bộ TicketBlitz</p>
                      <span
                        className={`text-xs font-bold ${
                          walletEnough ? 'text-emerald-400' : 'text-rose-400'
                        }`}
                      >
                        {formatVnd(walletBalance)}
                      </span>
                    </div>
                    <p className="mt-1 text-xs text-zinc-400">
                      Thanh toán tức thì trong 1 bước với khóa giao dịch nguyên tử.
                    </p>
                    {!walletEnough && (
                      <p className="mt-1.5 text-[11px] font-medium text-rose-400">
                        Số dư hiện tại chưa đủ cho đơn hàng này.
                      </p>
                    )}
                  </div>
                </button>
              </div>

              <button
                type="button"
                disabled={
                  createOrderMutation.isPending ||
                  (paymentMethod === 'INTERNAL_WALLET' && !walletEnough)
                }
                onClick={() => createOrderMutation.mutate()}
                className="mt-6 flex w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-violet-600 to-fuchsia-600 py-3.5 text-sm font-bold text-white shadow-lg shadow-violet-600/25 hover:brightness-110 disabled:opacity-50 transition-all"
              >
                {createOrderMutation.isPending
                  ? 'Đang xử lý đơn hàng...'
                  : paymentMethod === 'INTERNAL_WALLET'
                    ? `Thanh toán ngay ${formatVnd(totalAmount)}`
                    : `Tạo mã VietQR (${formatVnd(totalAmount)})`}
              </button>
            </div>
          )}
        </div>

        {/* Right: Order Snapshot Summary */}
        <aside className="lg:col-span-5 rounded-3xl border border-zinc-800 bg-zinc-900/70 p-6">
          <h3 className="text-base font-bold text-white mb-4">Tóm tắt đơn hàng</h3>
          <div className="flex gap-3.5 pb-4 border-b border-zinc-800">
            <img
              src={state.event.bannerUrl}
              alt={state.event.title}
              className="h-16 w-20 rounded-xl object-cover shrink-0"
            />
            <div className="min-w-0">
              <p className="text-sm font-bold text-white line-clamp-2">{state.event.title}</p>
              <p className="mt-1 text-xs text-zinc-400 truncate">
                {state.event.venue}, {state.event.city}
              </p>
              <p className="text-[11px] text-violet-300 mt-0.5">
                {formatDateTime(state.event.startTime)}
              </p>
            </div>
          </div>

          <div className="py-4 space-y-2.5 border-b border-zinc-800">
            {state.seats.map((seat) => (
              <div key={seat.seatCode} className="flex items-center justify-between text-xs">
                <span className="text-zinc-300">
                  Ghế <strong className="text-white">{seat.seatCode}</strong> ({seat.tierName})
                </span>
                <span className="font-semibold text-zinc-100">{formatVnd(seat.unitPrice)}</span>
              </div>
            ))}
          </div>

          <div className="pt-4 flex items-center justify-between">
            <span className="text-sm font-semibold text-zinc-300">Tổng thanh toán</span>
            <span className="text-xl font-extrabold text-violet-300">
              {formatVnd(totalAmount)}
            </span>
          </div>

          <div className="mt-5 flex items-start gap-2 rounded-xl bg-zinc-950/70 p-3 text-[11px] text-zinc-400 border border-zinc-800/70">
            <ShieldCheck className="h-4 w-4 text-emerald-400 shrink-0 mt-0.5" />
            <span>
              Giá vé đã được chụp cố định (Order Snapshot) và không thay đổi trong suốt quá trình
              thanh toán.
            </span>
          </div>
        </aside>
      </div>
    </div>
  );
}
