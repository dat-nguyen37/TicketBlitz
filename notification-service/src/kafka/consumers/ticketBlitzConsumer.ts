import { Consumer, EachMessagePayload, Kafka, logLevel } from 'kafkajs';
import { env } from '../../config/env';
import { logger, withTrace } from '../../config/logger';
import { kafkaMessagesProcessedTotal } from '../../config/metrics';
import { realtimeEmitter } from '../../realtime/realtimeEmitter';
import { processedEventRepository } from '../../repositories/processedEventRepository';
import { notificationService } from '../../services/notificationService';
import { qrTicketService } from '../../services/qrTicketService';
import {
  KafkaEvent,
  KafkaTopics,
  PaymentRefundedPayload,
  SeatHeldPayload,
  SeatReleasedPayload,
  TicketIssuedPayload,
} from '../../types/events';

let consumerInstance: Consumer | null = null;

async function handleSeatHeld(event: KafkaEvent<SeatHeldPayload>): Promise<void> {
  const payload = event.payload;
  realtimeEmitter.emitSeatHeld(payload);
  withTrace(event.traceId).info(
    { eventId: payload.eventId, seatCode: payload.seatCode, userId: payload.userId },
    'Broadcasted seat:held to event room'
  );
}

async function handleSeatReleased(event: KafkaEvent<SeatReleasedPayload>): Promise<void> {
  const payload = event.payload;
  realtimeEmitter.emitSeatReleased(payload);
  withTrace(event.traceId).info(
    { eventId: payload.eventId, seatCode: payload.seatCode, reason: payload.reason },
    'Broadcasted seat:released to event room'
  );
}

async function handleTicketIssued(event: KafkaEvent<TicketIssuedPayload>): Promise<void> {
  const claimed = await processedEventRepository.tryClaimEvent(event.eventId, event.eventType);
  if (!claimed) {
    withTrace(event.traceId).info({ kafkaEventId: event.eventId }, 'Skipping duplicate ticket.issued event');
    return;
  }

  const payload = event.payload;
  const tickets = await qrTicketService.issueTicketsForOrder(payload);
  const seatCodes = payload.tickets.map((t) => t.seatCode);

  realtimeEmitter.emitSeatsSold(payload.eventId, seatCodes);
  realtimeEmitter.emitTicketIssued(payload.userId, {
    orderId: payload.orderId,
    orderCode: payload.orderCode,
    eventId: payload.eventId,
    eventName: payload.eventName,
    ticketCount: tickets.length,
    tickets,
  });

  await notificationService.createAndPush(
    payload.userId,
    'TICKET_ISSUED',
    `Ve dien tu da san sang - ${payload.eventName}`,
    `Don hang ${payload.orderCode} da xuat thanh cong ${tickets.length} ve (Ghe: ${seatCodes.join(', ')}).`,
    {
      orderId: payload.orderId,
      orderCode: payload.orderCode,
      eventId: payload.eventId,
      seatCodes,
    }
  );

  withTrace(event.traceId).info(
    { orderCode: payload.orderCode, userId: payload.userId, ticketCount: tickets.length },
    'Issued QR e-tickets and pushed realtime notification'
  );
}

async function handlePaymentRefunded(event: KafkaEvent<PaymentRefundedPayload>): Promise<void> {
  const claimed = await processedEventRepository.tryClaimEvent(event.eventId, event.eventType);
  if (!claimed) {
    withTrace(event.traceId).info({ kafkaEventId: event.eventId }, 'Skipping duplicate payment.refunded event');
    return;
  }

  const payload = event.payload;
  realtimeEmitter.emitPaymentRefunded(payload.userId, payload);

  const formattedAmount = new Intl.NumberFormat('vi-VN').format(payload.refundAmount);
  await notificationService.createAndPush(
    payload.userId,
    'PAYMENT_REFUNDED',
    `Hoan tien tu dong vao Vi - Don ${payload.orderCode}`,
    `He thong da hoan ${formattedAmount} VND vao vi noi bo cho don hang ${payload.orderCode}. Ly do: ${payload.reason || 'Ghe khong con kha dung'}.`,
    {
      orderId: payload.orderId,
      orderCode: payload.orderCode,
      refundAmount: payload.refundAmount,
      walletBalanceAfter: payload.walletBalanceAfter,
    }
  );

  withTrace(event.traceId).info(
    { orderCode: payload.orderCode, userId: payload.userId, refundAmount: payload.refundAmount },
    'Processed payment.refunded and pushed realtime notification'
  );
}

async function processMessage({ topic, message }: EachMessagePayload): Promise<void> {
  if (!message.value) {
    return;
  }

  let parsed: KafkaEvent<unknown>;
  try {
    parsed = JSON.parse(message.value.toString('utf8')) as KafkaEvent<unknown>;
  } catch (err) {
    kafkaMessagesProcessedTotal.inc({ topic, status: 'parse_error' });
    logger.error({ err, topic }, 'Failed to parse Kafka message JSON');
    return;
  }

  try {
    switch (topic) {
      case KafkaTopics.SEAT_HELD:
        await handleSeatHeld(parsed as KafkaEvent<SeatHeldPayload>);
        break;
      case KafkaTopics.SEAT_RELEASED:
        await handleSeatReleased(parsed as KafkaEvent<SeatReleasedPayload>);
        break;
      case KafkaTopics.TICKET_ISSUED:
        await handleTicketIssued(parsed as KafkaEvent<TicketIssuedPayload>);
        break;
      case KafkaTopics.PAYMENT_REFUNDED:
        await handlePaymentRefunded(parsed as KafkaEvent<PaymentRefundedPayload>);
        break;
      default:
        withTrace(parsed.traceId).warn({ topic }, 'Received message on unhandled topic');
    }
    kafkaMessagesProcessedTotal.inc({ topic, status: 'success' });
  } catch (err) {
    kafkaMessagesProcessedTotal.inc({ topic, status: 'error' });
    withTrace(parsed.traceId).error(
      { err, topic, kafkaEventId: parsed.eventId },
      'Error handling Kafka message'
    );
  }
}

export async function startKafkaConsumer(): Promise<void> {
  const kafka = new Kafka({
    clientId: env.serviceName,
    brokers: env.kafkaBrokers,
    logLevel: logLevel.WARN,
    retry: {
      initialRetryTime: 500,
      retries: 5,
    },
  });

  const consumer = kafka.consumer({ groupId: env.kafkaGroupId });
  await consumer.connect();

  await consumer.subscribe({
    topics: [
      KafkaTopics.SEAT_HELD,
      KafkaTopics.SEAT_RELEASED,
      KafkaTopics.TICKET_ISSUED,
      KafkaTopics.PAYMENT_REFUNDED,
    ],
    fromBeginning: false,
  });

  await consumer.run({
    eachMessage: processMessage,
  });

  consumerInstance = consumer;
  logger.info(
    { brokers: env.kafkaBrokers, groupId: env.kafkaGroupId },
    'KafkaJS consumer subscribed to TicketBlitz topics'
  );
}

export async function stopKafkaConsumer(): Promise<void> {
  if (consumerInstance) {
    await consumerInstance.disconnect();
    consumerInstance = null;
    logger.info('KafkaJS consumer disconnected');
  }
}
