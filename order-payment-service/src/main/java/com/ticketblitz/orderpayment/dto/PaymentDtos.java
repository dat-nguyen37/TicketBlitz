package com.ticketblitz.orderpayment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    /**
     * SePay Webhook JSON payload (https://docs.sepay.vn/tich-hop-webhooks.html).
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SePayWebhookRequest {
        private Long id;
        private String gateway;
        private String transactionDate;
        private String accountNumber;
        private String code;
        private String content;
        private String transferType;
        private BigDecimal transferAmount;
        private String referenceCode;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SePayWebhookResponse {
        private boolean processed;
        private String orderCode;
        private String status;
        private String message;
    }
}
