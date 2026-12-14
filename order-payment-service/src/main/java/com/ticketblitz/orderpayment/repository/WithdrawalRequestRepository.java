package com.ticketblitz.orderpayment.repository;

import com.ticketblitz.orderpayment.domain.WithdrawalRequest;
import com.ticketblitz.orderpayment.domain.WithdrawalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WithdrawalRequestRepository extends JpaRepository<WithdrawalRequest, UUID> {

    Page<WithdrawalRequest> findAllByUserId(UUID userId, Pageable pageable);

    Page<WithdrawalRequest> findAllByStatus(WithdrawalStatus status, Pageable pageable);

    long countByStatus(WithdrawalStatus status);
}
