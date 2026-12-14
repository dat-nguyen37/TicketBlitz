package com.ticketblitz.orderpayment.service.impl;

import com.ticketblitz.common.event.PaymentRefundedPayload;
import com.ticketblitz.common.event.TicketFailedPayload;
import com.ticketblitz.orderpayment.config.SePayProperties;
import com.ticketblitz.orderpayment.domain.Order;
import com.ticketblitz.orderpayment.domain.OrderStatus;
import com.ticketblitz.orderpayment.domain.Payment;
import com.ticketblitz.orderpayment.domain.PaymentMethod;
import com.ticketblitz.orderpayment.domain.PaymentStatus;
import com.ticketblitz.orderpayment.domain.Wallet;
import com.ticketblitz.orderpayment.domain.WalletTransaction;
import com.ticketblitz.orderpayment.domain.WalletTransactionType;
import com.ticketblitz.orderpayment.kafka.OrderEventPublisher;
import com.ticketblitz.orderpayment.repository.OrderRepository;
import com.ticketblitz.orderpayment.repository.PaymentRepository;
import com.ticketblitz.orderpayment.repository.ProcessedEventRepository;
import com.ticketblitz.orderpayment.repository.WalletRepository;
import com.ticketblitz.orderpayment.repository.WalletTransactionRepository;
import com.ticketblitz.orderpayment.strategy.WalletRefundStrategy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies Phase 6 Saga Choreography requirement:
 * ticket.failed triggers automatic idempotent refund into the user's internal wallet + emits payment.refunded.
 */
class PaymentSagaRefundTest {

    @Test
    @DisplayName("ticket.failed credits internal wallet, marks order REFUNDED, publishes payment.refunded, and is idempotent")
    void handleTicketFailed_autoRefundsToWalletAndIsIdempotent() {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        String orderCode = "TB990011";
        BigDecimal initialBalance = BigDecimal.valueOf(1_000_000);
        BigDecimal refundAmount = BigDecimal.valueOf(2_500_000);

        Wallet wallet = Wallet.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .balance(initialBalance)
                .currency("VND")
                .build();

        Order order = Order.builder()
                .id(orderId)
                .orderCode(orderCode)
                .userId(userId)
                .eventId(UUID.randomUUID())
                .eventName("Neon Horizon Live Tour")
                .eventVenue("My Dinh Stadium")
                .status(OrderStatus.PAID)
                .paymentMethod(PaymentMethod.SEPAY_QR)
                .totalAmount(refundAmount)
                .build();

        Payment payment = Payment.builder()
                .id(UUID.randomUUID())
                .order(order)
                .userId(userId)
                .paymentMethod(PaymentMethod.SEPAY_QR)
                .amount(refundAmount)
                .status(PaymentStatus.SUCCESS)
                .idempotencyKey("SEPAY_TX:9988")
                .build();

        WalletRepository walletRepository = mock(WalletRepository.class);
        WalletTransactionRepository walletTxRepo = mock(WalletTransactionRepository.class);
        OrderRepository orderRepository = mock(OrderRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        ProcessedEventRepository processedEventRepo = mock(ProcessedEventRepository.class);
        OrderEventPublisher eventPublisher = mock(OrderEventPublisher.class);
        OrderServiceImpl orderServiceImpl = mock(OrderServiceImpl.class);

        when(walletRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(wallet));
        when(walletTxRepo.existsByIdempotencyKey("REFUND:" + orderId)).thenReturn(false);
        when(orderRepository.findWithItemsById(orderId)).thenReturn(Optional.of(order));
        when(paymentRepository.findFirstByOrderIdOrderByCreatedAtDesc(orderId)).thenReturn(Optional.of(payment));

        String kafkaEventId = "evt-failed-001";
        when(processedEventRepo.existsByEventId(kafkaEventId)).thenReturn(false, true);

        WalletRefundStrategy refundStrategy = new WalletRefundStrategy(walletRepository, walletTxRepo);
        PaymentServiceImpl paymentService = new PaymentServiceImpl(
                new SePayProperties(),
                orderRepository,
                paymentRepository,
                processedEventRepo,
                eventPublisher,
                refundStrategy,
                orderServiceImpl);

        TicketFailedPayload payload = TicketFailedPayload.builder()
                .orderId(orderId)
                .orderCode(orderCode)
                .userId(userId)
                .eventId(order.getEventId())
                .seatCodes(List.of("A1"))
                .refundAmount(refundAmount)
                .reason("Seat A1 is no longer available")
                .build();

        // First invocation: processes refund
        paymentService.handleTicketFailed(kafkaEventId, "ticket.failed", payload);

        assertThat(wallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(3_500_000));
        assertThat(order.getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);

        ArgumentCaptor<WalletTransaction> txCaptor = ArgumentCaptor.forClass(WalletTransaction.class);
        verify(walletTxRepo, times(1)).save(txCaptor.capture());
        assertThat(txCaptor.getValue().getType()).isEqualTo(WalletTransactionType.REFUND);
        assertThat(txCaptor.getValue().getBalanceAfter()).isEqualByComparingTo(BigDecimal.valueOf(3_500_000));

        ArgumentCaptor<PaymentRefundedPayload> refundedCaptor = ArgumentCaptor.forClass(PaymentRefundedPayload.class);
        verify(eventPublisher, times(1)).publishPaymentRefunded(refundedCaptor.capture());
        assertThat(refundedCaptor.getValue().getWalletBalanceAfter()).isEqualByComparingTo(BigDecimal.valueOf(3_500_000));

        // Second invocation with same kafkaEventId: skipped idempotently
        paymentService.handleTicketFailed(kafkaEventId, "ticket.failed", payload);

        verify(walletTxRepo, times(1)).save(any());
        verify(eventPublisher, times(1)).publishPaymentRefunded(any());
        verify(walletRepository, never()).delete(any());
    }
}
