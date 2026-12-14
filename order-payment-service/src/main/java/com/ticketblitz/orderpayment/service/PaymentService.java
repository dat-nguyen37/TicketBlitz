package com.ticketblitz.orderpayment.service;

import com.ticketblitz.common.event.TicketFailedPayload;
import com.ticketblitz.common.event.TicketIssuedPayload;
import com.ticketblitz.orderpayment.dto.OrderDtos;
import com.ticketblitz.orderpayment.dto.PaymentDtos;

import java.util.UUID;

public interface PaymentService {

    PaymentDtos.SePayWebhookResponse handleSePayWebhook(
            String authorizationHeader,
            String idempotencyKeyHeader,
            PaymentDtos.SePayWebhookRequest request);

    OrderDtos.OrderResponse confirmSePaySandbox(UUID orderId, UUID userId);

    void handleTicketFailed(String kafkaEventId, String eventType, TicketFailedPayload payload);

    void handleTicketIssued(String kafkaEventId, String eventType, TicketIssuedPayload payload);
}
