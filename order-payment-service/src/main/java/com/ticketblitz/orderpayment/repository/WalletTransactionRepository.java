package com.ticketblitz.orderpayment.repository;

import com.ticketblitz.orderpayment.domain.WalletTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, UUID> {

    Page<WalletTransaction> findAllByWalletId(UUID walletId, Pageable pageable);

    boolean existsByIdempotencyKey(String idempotencyKey);
}
