package com.ticketblitz.orderpayment.strategy;

import com.ticketblitz.orderpayment.config.SePayProperties;
import com.ticketblitz.orderpayment.domain.Order;
import com.ticketblitz.orderpayment.domain.Payment;
import com.ticketblitz.orderpayment.domain.PaymentMethod;
import com.ticketblitz.orderpayment.domain.PaymentStatus;
import com.ticketblitz.orderpayment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SePayQrPaymentStrategy implements PaymentStrategy {

    private final SePayProperties sePayProperties;
    private final PaymentRepository paymentRepository;

    @Override
    public PaymentMethod supportedMethod() {
        return PaymentMethod.SEPAY_QR;
    }

    @Override
    public Payment initiate(Order order) {
        String transferContent = "TB" + order.getOrderCode();
        String amountStr = order.getTotalAmount().stripTrailingZeros().toPlainString();
        String qrUrl = String.format(
                "https://qr.sepay.vn/img?acc=%s&bank=%s&amount=%s&des=%s",
                encode(sePayProperties.getAccountNumber()),
                encode(sePayProperties.getBankCode()),
                encode(amountStr),
                encode(transferContent));

        Payment payment = Payment.builder()
                .id(UUID.randomUUID())
                .order(order)
                .userId(order.getUserId())
                .paymentMethod(PaymentMethod.SEPAY_QR)
                .amount(order.getTotalAmount())
                .status(PaymentStatus.PENDING)
                .idempotencyKey("SEPAY_INIT:" + order.getId())
                .qrUrl(qrUrl)
                .transferContent(transferContent)
                .build();

        return paymentRepository.save(payment);
    }

    private String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
