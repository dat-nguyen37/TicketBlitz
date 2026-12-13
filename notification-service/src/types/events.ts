export const KafkaTopics = {
  SEAT_HELD: 'seat.held',
  SEAT_RELEASED: 'seat.released',
  ORDER_PAID: 'order.paid',
  TICKET_ISSUED: 'ticket.issued',
  TICKET_FAILED: 'ticket.failed',
  PAYMENT_REFUNDED: 'payment.refunded',
} as const;

export type KafkaTopic = (typeof KafkaTopics)[keyof typeof KafkaTopics];

export interface KafkaEvent<T> {
  eventId: string;
  eventType: string;
  traceId: string;
  timestamp: string;
  payload: T;
}

export interface SeatHeldPayload {
  eventId: string;
  seatCode: string;
  userId: string;
  orderId?: string;
  expiresAt: string;
}

export interface SeatReleasedPayload {
  eventId: string;
  seatCode: string;
  reason: string;
}

export interface IssuedSeatDetail {
  seatCode: string;
  tierName: string;
  price: number;
}

export interface TicketIssuedPayload {
  orderId: string;
  orderCode: string;
  userId: string;
  eventId: string;
  eventName: string;
  venue: string;
  eventStartTime: string;
  tickets: IssuedSeatDetail[];
}

export interface PaymentRefundedPayload {
  orderId: string;
  orderCode: string;
  userId: string;
  refundAmount: number;
  walletBalanceAfter: number;
  reason: string;
  refundedAt: string;
}
