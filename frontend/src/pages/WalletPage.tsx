import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowDownLeft,
  ArrowUpRight,
  Building2,
  CreditCard,
  History,
  Send,
  Wallet as WalletIcon,
} from 'lucide-react';
import { Pagination } from '../components/Pagination';
import { useToast } from '../context/ToastContext';
import { apiRequest } from '../lib/apiClient';
import { formatDateTime, formatVnd, TX_TYPE_LABELS } from '../lib/format';
import type {
  PageResponse,
  WalletResponse,
  WalletTransaction,
  WithdrawalRequestItem,
} from '../types/api';

export function WalletPage() {
  const queryClient = useQueryClient();
  const { showToast } = useToast();

  const [txPage, setTxPage] = useState(0);
  const [wdPage, setWdPage] = useState(0);

  const [amount, setAmount] = useState('500000');
  const [bankName, setBankName] = useState('Vietcombank');
  const [bankAccountNumber, setBankAccountNumber] = useState('');
  const [bankAccountName, setBankAccountName] = useState('');

  const { data: wallet } = useQuery({
    queryKey: ['wallet'],
    queryFn: () => apiRequest<WalletResponse>('/api/wallet'),
  });

  const { data: txData, isLoading: loadingTx } = useQuery({
    queryKey: ['wallet-transactions', txPage],
    queryFn: () =>
      apiRequest<PageResponse<WalletTransaction>>(
        `/api/wallet/transactions?page=${txPage}&size=8`
      ),
  });

  const { data: wdData } = useQuery({
    queryKey: ['wallet-withdrawals', wdPage],
    queryFn: () =>
      apiRequest<PageResponse<WithdrawalRequestItem>>(
        `/api/wallet/withdrawals?page=${wdPage}&size=5`
      ),
  });

  const withdrawMutation = useMutation({
    mutationFn: () =>
      apiRequest<WithdrawalRequestItem>('/api/wallet/withdrawals', {
        method: 'POST',
        body: JSON.stringify({
          amount: Number(amount),
          bankName,
          bankAccountNumber,
          bankAccountName,
        }),
      }),
    onSuccess: () => {
      setBankAccountNumber('');
      setBankAccountName('');
      void queryClient.invalidateQueries({ queryKey: ['wallet'] });
      void queryClient.invalidateQueries({ queryKey: ['wallet-transactions'] });
      void queryClient.invalidateQueries({ queryKey: ['wallet-withdrawals'] });
      showToast(
        'Đã gửi yêu cầu rút tiền',
        'Yêu cầu của bạn đang chờ quản trị viên duyệt chuyển khoản.',
        'success'
      );
    },
    onError: (err) => {
      showToast(
        'Không thể tạo yêu cầu rút tiền',
        err instanceof Error ? err.message : 'Vui lòng kiểm tra lại số dư.',
        'error'
      );
    },
  });

  const handleWithdrawSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    withdrawMutation.mutate();
  };

  return (
    <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6 lg:px-8">
      <div className="mb-8">
        <h1 className="text-2xl sm:text-3xl font-extrabold text-white">Ví điện tử TicketBlitz</h1>
        <p className="mt-1 text-sm text-zinc-400">
          Theo dõi số dư khả dụng, lịch sử sổ cái minh bạch và rút tiền về tài khoản ngân hàng
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
        {/* Left: Wallet Balance Card + Withdrawal Form */}
        <div className="lg:col-span-5 space-y-6">
          <div className="relative overflow-hidden rounded-3xl border border-violet-500/30 bg-gradient-to-br from-violet-900/50 via-zinc-900 to-fuchsia-950/40 p-7 shadow-2xl">
            <div className="flex items-center justify-between">
              <span className="inline-flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-violet-300">
                <WalletIcon className="h-4 w-4" />
                Số dư khả dụng
              </span>
              <span className="rounded-full bg-zinc-950/60 px-2.5 py-1 text-[11px] font-bold text-zinc-300 border border-zinc-800">
                {wallet?.currency || 'VND'}
              </span>
            </div>
            <p className="mt-4 text-3xl sm:text-4xl font-extrabold text-white tracking-tight">
              {formatVnd(wallet?.balance)}
            </p>
            <p className="mt-3 text-xs text-zinc-400">
              Cập nhật gần nhất: {formatDateTime(wallet?.updatedAt)}
            </p>
          </div>

          <div className="rounded-3xl border border-zinc-800 bg-zinc-900/70 p-6">
            <h2 className="text-base font-bold text-white flex items-center gap-2 mb-4">
              <Building2 className="h-4 w-4 text-violet-400" />
              Gửi yêu cầu rút tiền về ngân hàng
            </h2>

            <form onSubmit={handleWithdrawSubmit} className="space-y-3.5">
              <div>
                <label className="mb-1 block text-xs font-medium text-zinc-300">
                  Số tiền muốn rút (tối thiểu 50.000đ)
                </label>
                <input
                  type="number"
                  min={50000}
                  step={10000}
                  required
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3.5 py-2.5 text-sm text-white focus:border-violet-500 focus:outline-none"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-zinc-300">Ngân hàng</label>
                <input
                  type="text"
                  required
                  value={bankName}
                  onChange={(e) => setBankName(e.target.value)}
                  placeholder="Vietcombank, MB Bank, Techcombank..."
                  className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3.5 py-2.5 text-sm text-white focus:border-violet-500 focus:outline-none"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-zinc-300">
                  Số tài khoản ngân hàng
                </label>
                <input
                  type="text"
                  required
                  value={bankAccountNumber}
                  onChange={(e) => setBankAccountNumber(e.target.value)}
                  placeholder="0123456789"
                  className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3.5 py-2.5 text-sm text-white focus:border-violet-500 focus:outline-none"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-zinc-300">
                  Tên chủ tài khoản (không dấu)
                </label>
                <input
                  type="text"
                  required
                  value={bankAccountName}
                  onChange={(e) => setBankAccountName(e.target.value)}
                  placeholder="NGUYEN VAN MINH"
                  className="w-full rounded-xl border border-zinc-800 bg-zinc-950 px-3.5 py-2.5 text-sm text-white uppercase focus:border-violet-500 focus:outline-none"
                />
              </div>

              <button
                type="submit"
                disabled={withdrawMutation.isPending}
                className="mt-2 flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-violet-600 to-fuchsia-600 py-3 text-sm font-semibold text-white shadow-lg shadow-violet-600/20 hover:brightness-110 disabled:opacity-50"
              >
                <Send className="h-4 w-4" />
                {withdrawMutation.isPending ? 'Đang gửi...' : 'Gửi yêu cầu rút tiền'}
              </button>
            </form>
          </div>
        </div>

        {/* Right: Ledger History & Withdrawals */}
        <div className="lg:col-span-7 space-y-6">
          <div className="rounded-3xl border border-zinc-800 bg-zinc-900/70 p-6">
            <h2 className="text-base font-bold text-white flex items-center gap-2 mb-4">
              <History className="h-4 w-4 text-violet-400" />
              Sổ cái biến động số dư
            </h2>

            {loadingTx ? (
              <div className="space-y-2.5">
                {Array.from({ length: 4 }).map((_, i) => (
                  <div key={i} className="h-16 animate-pulse rounded-xl bg-zinc-950/60" />
                ))}
              </div>
            ) : !txData?.items?.length ? (
              <p className="py-10 text-center text-xs text-zinc-500">Chưa có giao dịch nào.</p>
            ) : (
              <>
                <div className="space-y-2.5">
                  {txData.items.map((tx) => {
                    const isCredit =
                      tx.type === 'DEPOSIT' ||
                      tx.type === 'REFUND' ||
                      tx.type === 'WITHDRAWAL_REVERSAL';
                    return (
                      <div
                        key={tx.id}
                        className="flex items-center justify-between gap-4 rounded-2xl border border-zinc-800/70 bg-zinc-950/60 p-4"
                      >
                        <div className="flex items-start gap-3 min-w-0">
                          <div
                            className={`mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl ${
                              isCredit
                                ? 'bg-emerald-500/15 text-emerald-400'
                                : 'bg-rose-500/15 text-rose-400'
                            }`}
                          >
                            {isCredit ? (
                              <ArrowDownLeft className="h-4 w-4" />
                            ) : (
                              <ArrowUpRight className="h-4 w-4" />
                            )}
                          </div>
                          <div className="min-w-0">
                            <p className="text-xs font-bold text-white">
                              {TX_TYPE_LABELS[tx.type]}
                            </p>
                            <p className="text-xs text-zinc-400 truncate">{tx.description}</p>
                            <p className="mt-0.5 text-[11px] text-zinc-500">
                              {formatDateTime(tx.createdAt)}
                            </p>
                          </div>
                        </div>
                        <div className="text-right shrink-0">
                          <p
                            className={`text-sm font-bold ${
                              isCredit ? 'text-emerald-400' : 'text-rose-400'
                            }`}
                          >
                            {isCredit ? '+' : '-'}
                            {formatVnd(tx.amount)}
                          </p>
                          <p className="text-[11px] text-zinc-500">
                            Số dư: {formatVnd(tx.balanceAfter)}
                          </p>
                        </div>
                      </div>
                    );
                  })}
                </div>

                <Pagination
                  page={txData.page}
                  totalPages={txData.totalPages}
                  totalElements={txData.totalElements}
                  onPageChange={setTxPage}
                />
              </>
            )}
          </div>

          <div className="rounded-3xl border border-zinc-800 bg-zinc-900/70 p-6">
            <h2 className="text-base font-bold text-white flex items-center gap-2 mb-4">
              <CreditCard className="h-4 w-4 text-fuchsia-400" />
              Yêu cầu rút tiền gần đây
            </h2>
            {!wdData?.items?.length ? (
              <p className="py-6 text-center text-xs text-zinc-500">
                Bạn chưa gửi yêu cầu rút tiền nào.
              </p>
            ) : (
              <>
                <div className="space-y-2.5">
                  {wdData.items.map((w) => (
                    <div
                      key={w.id}
                      className="flex items-center justify-between gap-4 rounded-2xl border border-zinc-800/70 bg-zinc-950/60 p-4 text-xs"
                    >
                      <div>
                        <p className="font-bold text-white">
                          {w.bankName} • {w.bankAccountNumber}
                        </p>
                        <p className="text-zinc-400">{w.bankAccountName}</p>
                        {w.adminNote && (
                          <p className="mt-1 text-[11px] text-amber-300">Ghi chú: {w.adminNote}</p>
                        )}
                      </div>
                      <div className="text-right">
                        <p className="text-sm font-bold text-white">{formatVnd(w.amount)}</p>
                        <span
                          className={`mt-1 inline-block rounded-full px-2.5 py-0.5 text-[10px] font-bold border ${
                            w.status === 'APPROVED'
                              ? 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30'
                              : w.status === 'REJECTED'
                                ? 'bg-rose-500/15 text-rose-300 border-rose-500/30'
                                : 'bg-amber-500/15 text-amber-300 border-amber-500/30'
                          }`}
                        >
                          {w.status}
                        </span>
                      </div>
                    </div>
                  ))}
                </div>

                <Pagination
                  page={wdData.page}
                  totalPages={wdData.totalPages}
                  totalElements={wdData.totalElements}
                  onPageChange={setWdPage}
                />
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
