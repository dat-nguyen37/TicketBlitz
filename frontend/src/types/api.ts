export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  errorCode?: string;
  fieldErrors?: Record<string, string>;
  traceId?: string;
  timestamp?: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export type UserRole = 'USER' | 'ADMIN';

export interface UserProfile {
  id: string;
  email: string;
  fullName: string;
  phone?: string;
  role: UserRole;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInMs: number;
  user: UserProfile;
}

export type EventCategory =
  | 'CONCERT'
  | 'FESTIVAL'
  | 'CONFERENCE'
  | 'ESPORTS'
  | 'THEATER'
  | 'COMEDY';

export type EventStatus =
  | 'PUBLISHED'
  | 'UPCOMING'
  | 'SOLD_OUT'
  | 'CANCELLED'
  | 'COMPLETED';

export interface EventSummary {
  id: string;
  title: string;
  slug: string;
  category: EventCategory;
  status: EventStatus;
  venue: string;
  city: string;
  bannerUrl: string;
  startTime: string;
  minPrice: number;
  totalSeats: number;
  availableSeats: number;
}

export interface SeatTier {
  id: string;
  name: string;
  price: number;
  colorHex: string;
  sortOrder: number;
}

export interface EventDetail extends EventSummary {
  description: string;
  organizer: string;
  endTime: string;
  seatTiers: SeatTier[];
}

export type SeatStatus = 'AVAILABLE' | 'LOCKED' | 'SOLD' | 'BLOCKED';

export interface SeatItem {
  id: string;
  seatCode: string;
  rowLabel: string;
  seatNumber: number;
  tierName: string;
  colorHex: string;
  price: number;
  status: SeatStatus;
  lockedByUserId?: string | null;
  holdRemainingSeconds?: number | null;
}

export interface SeatMapResponse {
  eventId: string;
  eventTitle: string;
  totalSeats: number;
  availableCount: number;
  lockedCount: number;
  soldCount: number;
  tiers: SeatTier[];
  seats: SeatItem[];
}

export interface HoldSeatsResponse {
  eventId: string;
  eventTitle: string;
  userId: string;
  seats: Array<{
    seatCode: string;
    tierName: string;
    price: number;
  }>;
  totalAmount: number;
  holdExpiresAt: string;
  uiCountdownSeconds: number;
}

export type PaymentMethod = 'SEPAY_QR' | 'INTERNAL_WALLET';
export type OrderStatus = 'PENDING' | 'PAID' | 'ISSUED' | 'REFUNDED' | 'CANCELLED' | 'EXPIRED';
export type PaymentStatus = 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED';

export interface OrderItem {
  id: string;
  seatCode: string;
  tierName: string;
  unitPrice: number;
}

export interface PaymentDetail {
  paymentId: string;
  paymentMethod: PaymentMethod;
  status: PaymentStatus;
  amount: number;
  qrUrl?: string | null;
  bankCode?: string | null;
  bankAccountNumber?: string | null;
  bankAccountName?: string | null;
  transferContent?: string | null;
  paidAt?: string | null;
}

export interface OrderResponse {
  id: string;
  orderCode: string;
  userId: string;
  eventId: string;
  eventName: string;
  eventVenue: string;
  eventStartTime?: string | null;
  status: OrderStatus;
  paymentMethod: PaymentMethod;
  totalAmount: number;
  expiresAt?: string | null;
  paidAt?: string | null;
  createdAt: string;
  items: OrderItem[];
  payment?: PaymentDetail | null;
}

export interface WalletResponse {
  id: string;
  userId: string;
  balance: number;
  currency: string;
  updatedAt: string;
}

export type WalletTransactionType =
  | 'DEPOSIT'
  | 'PAYMENT'
  | 'REFUND'
  | 'WITHDRAWAL'
  | 'WITHDRAWAL_REVERSAL';

export interface WalletTransaction {
  id: string;
  type: WalletTransactionType;
  amount: number;
  balanceBefore: number;
  balanceAfter: number;
  referenceId?: string | null;
  description: string;
  createdAt: string;
}

export type WithdrawalStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export interface WithdrawalRequestItem {
  id: string;
  userId: string;
  walletId: string;
  amount: number;
  bankName: string;
  bankAccountNumber: string;
  bankAccountName: string;
  status: WithdrawalStatus;
  adminNote?: string | null;
  reviewedBy?: string | null;
  reviewedAt?: string | null;
  createdAt: string;
}

export interface AnalyticsSummary {
  totalRevenue: number;
  totalOrders: number;
  paidOrders: number;
  refundedOrders: number;
  pendingWithdrawals: number;
}

export interface ETicket {
  _id: string;
  ticketCode: string;
  orderId: string;
  orderCode: string;
  userId: string;
  eventId: string;
  eventName: string;
  venue: string;
  eventStartTime: string;
  seatCode: string;
  tierName: string;
  price: number;
  qrCodeDataUrl: string;
  signature: string;
  status: 'VALID' | 'CHECKED_IN' | 'CANCELLED';
  createdAt: string;
}

export interface NotificationItem {
  _id: string;
  userId: string;
  type: 'TICKET_ISSUED' | 'PAYMENT_REFUNDED' | 'SEAT_RELEASED' | 'SYSTEM';
  title: string;
  message: string;
  metadata?: Record<string, unknown>;
  isRead: boolean;
  createdAt: string;
}
