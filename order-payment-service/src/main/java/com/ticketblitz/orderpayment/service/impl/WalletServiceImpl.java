package com.ticketblitz.orderpayment.service.impl;

import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.common.dto.SpringPageMapper;
import com.ticketblitz.common.exception.BusinessException;
import com.ticketblitz.common.exception.ErrorCode;
import com.ticketblitz.common.exception.ResourceNotFoundException;
import com.ticketblitz.orderpayment.domain.Wallet;
import com.ticketblitz.orderpayment.domain.WalletTransaction;
import com.ticketblitz.orderpayment.domain.WalletTransactionType;
import com.ticketblitz.orderpayment.domain.WithdrawalRequest;
import com.ticketblitz.orderpayment.domain.WithdrawalStatus;
import com.ticketblitz.orderpayment.dto.WalletDtos;
import com.ticketblitz.orderpayment.repository.WalletRepository;
import com.ticketblitz.orderpayment.repository.WalletTransactionRepository;
import com.ticketblitz.orderpayment.repository.WithdrawalRequestRepository;
import com.ticketblitz.orderpayment.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WalletServiceImpl implements WalletService {

    private static final int MAX_PAGE_SIZE = 100;

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final WithdrawalRequestRepository withdrawalRequestRepository;

    @Override
    @Transactional(readOnly = true)
    public WalletDtos.WalletResponse getUserWallet(UUID userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", userId));

        return WalletDtos.WalletResponse.builder()
                .id(wallet.getId())
                .userId(wallet.getUserId())
                .balance(wallet.getBalance())
                .currency(wallet.getCurrency())
                .updatedAt(wallet.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<WalletDtos.WalletTransactionResponse> getWalletTransactions(
            UUID userId, int page, int size, String sort) {

        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", userId));

        Pageable pageable = PageRequest.of(Math.max(0, page), clampSize(size), parseSort(sort));
        Page<WalletTransaction> txPage = walletTransactionRepository.findAllByWalletId(wallet.getId(), pageable);

        return SpringPageMapper.toPageResponse(txPage.map(tx -> WalletDtos.WalletTransactionResponse.builder()
                .id(tx.getId())
                .type(tx.getType())
                .amount(tx.getAmount())
                .balanceBefore(tx.getBalanceBefore())
                .balanceAfter(tx.getBalanceAfter())
                .referenceId(tx.getReferenceId())
                .description(tx.getDescription())
                .createdAt(tx.getCreatedAt())
                .build()));
    }

    @Override
    @Transactional
    public WalletDtos.WithdrawalResponse requestWithdrawal(UUID userId, WalletDtos.CreateWithdrawalRequest request) {
        Wallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", userId));

        BigDecimal balanceBefore = wallet.getBalance();
        if (balanceBefore.compareTo(request.getAmount()) < 0) {
            throw new BusinessException(
                    ErrorCode.INSUFFICIENT_BALANCE,
                    "Insufficient wallet balance for withdrawal. Available: " + balanceBefore);
        }

        BigDecimal balanceAfter = balanceBefore.subtract(request.getAmount());
        wallet.setBalance(balanceAfter);
        walletRepository.save(wallet);

        WithdrawalRequest withdrawal = withdrawalRequestRepository.save(WithdrawalRequest.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .wallet(wallet)
                .amount(request.getAmount())
                .bankName(request.getBankName().trim())
                .bankAccountNumber(request.getBankAccountNumber().trim())
                .bankAccountName(request.getBankAccountName().trim())
                .status(WithdrawalStatus.PENDING)
                .build());

        walletTransactionRepository.save(WalletTransaction.builder()
                .id(UUID.randomUUID())
                .wallet(wallet)
                .type(WalletTransactionType.WITHDRAWAL)
                .amount(request.getAmount())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .referenceId(withdrawal.getId().toString())
                .description("Withdrawal request to " + withdrawal.getBankName() + " - " + withdrawal.getBankAccountNumber())
                .idempotencyKey("WITHDRAW_REQ:" + withdrawal.getId())
                .build());

        return toWithdrawalResponse(withdrawal);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<WalletDtos.WithdrawalResponse> getUserWithdrawals(
            UUID userId, int page, int size, String sort) {
        Pageable pageable = PageRequest.of(Math.max(0, page), clampSize(size), parseSort(sort));
        Page<WithdrawalRequest> result = withdrawalRequestRepository.findAllByUserId(userId, pageable);
        return SpringPageMapper.toPageResponse(result.map(this::toWithdrawalResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<WalletDtos.WithdrawalResponse> getAdminWithdrawals(
            WithdrawalStatus status, int page, int size, String sort) {
        Pageable pageable = PageRequest.of(Math.max(0, page), clampSize(size), parseSort(sort));
        Page<WithdrawalRequest> result = status != null
                ? withdrawalRequestRepository.findAllByStatus(status, pageable)
                : withdrawalRequestRepository.findAll(pageable);
        return SpringPageMapper.toPageResponse(result.map(this::toWithdrawalResponse));
    }

    @Override
    @Transactional
    public WalletDtos.WithdrawalResponse approveWithdrawal(
            UUID withdrawalId, UUID adminId, WalletDtos.ReviewWithdrawalRequest request) {
        WithdrawalRequest withdrawal = withdrawalRequestRepository.findById(withdrawalId)
                .orElseThrow(() -> new ResourceNotFoundException("WithdrawalRequest", withdrawalId));

        if (withdrawal.getStatus() != WithdrawalStatus.PENDING) {
            throw new BusinessException(ErrorCode.CONFLICT, "Withdrawal request has already been reviewed");
        }

        withdrawal.setStatus(WithdrawalStatus.APPROVED);
        withdrawal.setReviewedBy(adminId);
        withdrawal.setReviewedAt(Instant.now());
        if (request != null && StringUtils.hasText(request.getAdminNote())) {
            withdrawal.setAdminNote(request.getAdminNote().trim());
        }

        return toWithdrawalResponse(withdrawalRequestRepository.save(withdrawal));
    }

    @Override
    @Transactional
    public WalletDtos.WithdrawalResponse rejectWithdrawal(
            UUID withdrawalId, UUID adminId, WalletDtos.ReviewWithdrawalRequest request) {
        WithdrawalRequest withdrawal = withdrawalRequestRepository.findById(withdrawalId)
                .orElseThrow(() -> new ResourceNotFoundException("WithdrawalRequest", withdrawalId));

        if (withdrawal.getStatus() != WithdrawalStatus.PENDING) {
            throw new BusinessException(ErrorCode.CONFLICT, "Withdrawal request has already been reviewed");
        }

        Wallet wallet = walletRepository.findByIdForUpdate(withdrawal.getWallet().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", withdrawal.getWallet().getId()));

        BigDecimal balanceBefore = wallet.getBalance();
        BigDecimal balanceAfter = balanceBefore.add(withdrawal.getAmount());
        wallet.setBalance(balanceAfter);
        walletRepository.save(wallet);

        walletTransactionRepository.save(WalletTransaction.builder()
                .id(UUID.randomUUID())
                .wallet(wallet)
                .type(WalletTransactionType.WITHDRAWAL_REVERSAL)
                .amount(withdrawal.getAmount())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .referenceId(withdrawal.getId().toString())
                .description("Withdrawal rejected - funds returned to wallet")
                .idempotencyKey("WITHDRAW_REJ:" + withdrawal.getId())
                .build());

        withdrawal.setStatus(WithdrawalStatus.REJECTED);
        withdrawal.setReviewedBy(adminId);
        withdrawal.setReviewedAt(Instant.now());
        if (request != null && StringUtils.hasText(request.getAdminNote())) {
            withdrawal.setAdminNote(request.getAdminNote().trim());
        }

        return toWithdrawalResponse(withdrawalRequestRepository.save(withdrawal));
    }

    private WalletDtos.WithdrawalResponse toWithdrawalResponse(WithdrawalRequest w) {
        return WalletDtos.WithdrawalResponse.builder()
                .id(w.getId())
                .userId(w.getUserId())
                .walletId(w.getWallet().getId())
                .amount(w.getAmount())
                .bankName(w.getBankName())
                .bankAccountNumber(w.getBankAccountNumber())
                .bankAccountName(w.getBankAccountName())
                .status(w.getStatus())
                .adminNote(w.getAdminNote())
                .reviewedBy(w.getReviewedBy())
                .reviewedAt(w.getReviewedAt())
                .createdAt(w.getCreatedAt())
                .build();
    }

    private int clampSize(int size) {
        return Math.min(MAX_PAGE_SIZE, Math.max(1, size));
    }

    private Sort parseSort(String sort) {
        if (!StringUtils.hasText(sort)) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = sort.split(",");
        String property = parts[0].trim();
        List<String> allowed = List.of("createdAt", "amount", "status");
        if (!allowed.contains(property)) {
            property = "createdAt";
        }
        Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim())
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }
}
