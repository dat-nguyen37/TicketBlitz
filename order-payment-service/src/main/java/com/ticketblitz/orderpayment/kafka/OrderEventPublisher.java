package com.ticketblitz.orderpayment.kafka;

import com.ticketblitz.common.event.KafkaEvent;
import com.ticketblitz.common.event.KafkaTopics;
import com.ticketblitz.common.event.OrderPaidPayload;
import com.ticketblitz.common.event.PaymentRefundedPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publishOrderPaid(OrderPaidPayload payload) {
        KafkaEvent<OrderPaidPayload> event = KafkaEvent.of(KafkaTopics.ORDER_PAID, payload);
        sendAfterCommit(KafkaTopics.ORDER_PAID, payload.getOrderId().toString(), event);
    }

    public void publishPaymentRefunded(PaymentRefundedPayload payload) {
        KafkaEvent<PaymentRefundedPayload> event = KafkaEvent.of(KafkaTopics.PAYMENT_REFUNDED, payload);
        sendAfterCommit(KafkaTopics.PAYMENT_REFUNDED, payload.getOrderId().toString(), event);
    }

    private void sendAfterCommit(String topic, String key, KafkaEvent<?> event) {
        Runnable publishTask = () -> kafkaTemplate.send(topic, key, event).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish Kafka event [topic={}, eventId={}]: {}",
                        topic, event.getEventId(), ex.getMessage(), ex);
            } else {
                log.info("Published Kafka event [topic={}, key={}, eventId={}]",
                        topic, key, event.getEventId());
            }
        });

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publishTask.run();
                }
            });
        } else {
            publishTask.run();
        }
    }
}
