package com.ticketblitz.orderpayment.controller;

import com.ticketblitz.common.dto.ApiResponse;
import com.ticketblitz.common.trace.TraceConstants;
import com.ticketblitz.orderpayment.dto.OrderDtos;
import com.ticketblitz.orderpayment.dto.PaymentDtos;
import com.ticketblitz.orderpayment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/sepay/webhook")
    public ApiResponse<PaymentDtos.SePayWebhookResponse> sePayWebhook(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody PaymentDtos.SePayWebhookRequest request) {
        return ApiResponse.ok(paymentService.handleSePayWebhook(authorization, idempotencyKey, request));
    }

    @PostMapping("/sepay/sandbox-confirm/{orderId}")
    public ApiResponse<OrderDtos.OrderResponse> confirmSePaySandbox(
            @PathVariable UUID orderId,
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId) {
        return ApiResponse.ok("SePay sandbox transfer confirmed", paymentService.confirmSePaySandbox(orderId, userId));
    }
}
