import type { EventCategory, EventStatus, WalletTransactionType } from '../types/api';

export function formatVnd(amount: number | undefined | null): string {
  const safe = typeof amount === 'number' && !Number.isNaN(amount) ? amount : 0;
  return new Intl.NumberFormat('vi-VN', {
    style: 'currency',
    currency: 'VND',
    maximumFractionDigits: 0,
  }).format(safe);
}

export function formatDateTime(iso: string | undefined | null): string {
  if (!iso) return 'Đang cập nhật';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return new Intl.DateTimeFormat('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(d);
}

export function formatShortDate(iso: string | undefined | null): string {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return new Intl.DateTimeFormat('vi-VN', {
    weekday: 'short',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(d);
}

export const CATEGORY_LABELS: Record<EventCategory, string> = {
  CONCERT: 'Concert',
  FESTIVAL: 'Lễ hội',
  CONFERENCE: 'Hội nghị',
  ESPORTS: 'Esports',
  THEATER: 'Sân khấu',
  COMEDY: 'Hài kịch',
};

export const STATUS_LABELS: Record<EventStatus, string> = {
  PUBLISHED: 'Đang mở bán',
  UPCOMING: 'Sắp mở bán',
  SOLD_OUT: 'Hết vé',
  CANCELLED: 'Đã hủy',
  COMPLETED: 'Đã diễn ra',
};

export const TX_TYPE_LABELS: Record<WalletTransactionType, string> = {
  DEPOSIT: 'Nạp tiền',
  PAYMENT: 'Thanh toán vé',
  REFUND: 'Hoàn tiền tự động',
  WITHDRAWAL: 'Rút tiền',
  WITHDRAWAL_REVERSAL: 'Hoàn lại rút tiền',
};

export function formatCountdown(totalSeconds: number): string {
  const clamped = Math.max(0, totalSeconds);
  const mins = Math.floor(clamped / 60);
  const secs = clamped % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}
