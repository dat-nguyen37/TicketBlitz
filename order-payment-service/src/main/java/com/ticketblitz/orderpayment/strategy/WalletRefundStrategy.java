package com.ticketblitz.orderpayment.strategy;

import com.ticketblitz.common.exception.ResourceNotFoundException;
import com.ticketblitz.orderpayment.domain.Wallet;
import com.ticketblitz.orderpayment.domain.WalletTransaction;
import com.ticketblitz.orderpayment.domain.WalletTransactionType;
import com.ticketblitz.orderpayment.repository.WalletRepository;
import com.ticketblitz.orderpayment.repository.WalletTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class WalletRefundStrategy implements RefundStrategy {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;

    @Override
    public BigDecimal refundToUser(UUID userId, UUID orderId, String orderCode, BigDecimal amount, String reason) {
        String idempotencyKey = "REFUND:" + orderId;
        Wallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", userId));

        if (walletTransactionRepository.existsByIdempotencyKey(idempotencyKey)) {
            log.info("Refund already processed for order {}", orderCode);
            return wallet.getBalance();
        }

        BigDecimal balanceBefore = wallet.getBalance();
        BigDecimal balanceAfter = balanceBefore.add(amount);
        wallet.setBalance(balanceAfter);
        walletRepository.save(wallet);

        walletTransactionRepository.save(WalletTransaction.builder()
                .id(UUID.randomUUID())
                .wallet(wallet)
                .type(WalletTransactionType.REFUND)
                .amount(amount)
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .referenceId(orderCode)
                .description("Auto-refund for order " + orderCode + ": " + (reason != null ? reason : "Ticket issuance failed"))
                .idempotencyKey(idempotencyKey)
                .build());

        log.info("Refunded {} VND to wallet of user {} for order {}", amount, userId, orderCode);
        return balanceAfter;
    }
}
