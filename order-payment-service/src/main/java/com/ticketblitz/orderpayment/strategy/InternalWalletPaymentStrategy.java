package com.ticketblitz.orderpayment.strategy;

import com.ticketblitz.common.event.OrderPaidPayload;
import com.ticketblitz.common.exception.BusinessException;
import com.ticketblitz.common.exception.ErrorCode;
import com.ticketblitz.common.exception.ResourceNotFoundException;
import com.ticketblitz.orderpayment.domain.Order;
import com.ticketblitz.orderpayment.domain.OrderItem;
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
import com.ticketblitz.orderpayment.repository.WalletRepository;
import com.ticketblitz.orderpayment.repository.WalletTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class InternalWalletPaymentStrategy implements PaymentStrategy {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final OrderEventPublisher orderEventPublisher;

    @Override
    public PaymentMethod supportedMethod() {
        return PaymentMethod.INTERNAL_WALLET;
    }

    @Override
    public Payment initiate(Order order) {
        // Atomic row lock (SELECT ... FOR UPDATE)
        Wallet wallet = walletRepository.findByUserIdForUpdate(order.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", order.getUserId()));

        BigDecimal balanceBefore = wallet.getBalance();
        if (balanceBefore.compareTo(order.getTotalAmount()) < 0) {
            throw new BusinessException(
                    ErrorCode.INSUFFICIENT_BALANCE,
                    "Insufficient wallet balance. Available: " + balanceBefore + ", Required: " + order.getTotalAmount());
        }

        BigDecimal balanceAfter = balanceBefore.subtract(order.getTotalAmount());
        wallet.setBalance(balanceAfter);
        walletRepository.save(wallet);

        String txIdempotencyKey = "WALLET_PAY:" + order.getId();
        walletTransactionRepository.save(WalletTransaction.builder()
                .id(UUID.randomUUID())
                .wallet(wallet)
                .type(WalletTransactionType.PAYMENT)
                .amount(order.getTotalAmount())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .referenceId(order.getOrderCode())
                .description("Payment for order " + order.getOrderCode() + " (" + order.getEventName() + ")")
                .idempotencyKey(txIdempotencyKey)
                .build());

        Instant now = Instant.now();
        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(now);
        orderRepository.save(order);

        Payment payment = paymentRepository.save(Payment.builder()
                .id(UUID.randomUUID())
                .order(order)
                .userId(order.getUserId())
                .paymentMethod(PaymentMethod.INTERNAL_WALLET)
                .amount(order.getTotalAmount())
                .status(PaymentStatus.SUCCESS)
                .idempotencyKey(txIdempotencyKey)
                .externalTxId(txIdempotencyKey)
                .paidAt(now)
                .build());

        List<String> seatCodes = order.getItems().stream()
                .map(OrderItem::getSeatCode)
                .toList();

        orderEventPublisher.publishOrderPaid(OrderPaidPayload.builder()
                .orderId(order.getId())
                .orderCode(order.getOrderCode())
                .userId(order.getUserId())
                .eventId(order.getEventId())
                .eventName(order.getEventName())
                .seatCodes(seatCodes)
                .totalAmount(order.getTotalAmount())
                .paymentMethod(PaymentMethod.INTERNAL_WALLET.name())
                .paidAt(now)
                .build());

        return payment;
    }
}
