package com.ticketblitz.orderpayment.service;

import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.orderpayment.domain.WithdrawalStatus;
import com.ticketblitz.orderpayment.dto.WalletDtos;

import java.util.UUID;

public interface WalletService {

    WalletDtos.WalletResponse getUserWallet(UUID userId);

    PageResponse<WalletDtos.WalletTransactionResponse> getWalletTransactions(UUID userId, int page, int size, String sort);

    WalletDtos.WithdrawalResponse requestWithdrawal(UUID userId, WalletDtos.CreateWithdrawalRequest request);

    PageResponse<WalletDtos.WithdrawalResponse> getUserWithdrawals(UUID userId, int page, int size, String sort);

    PageResponse<WalletDtos.WithdrawalResponse> getAdminWithdrawals(WithdrawalStatus status, int page, int size, String sort);

    WalletDtos.WithdrawalResponse approveWithdrawal(UUID withdrawalId, UUID adminId, WalletDtos.ReviewWithdrawalRequest request);

    WalletDtos.WithdrawalResponse rejectWithdrawal(UUID withdrawalId, UUID adminId, WalletDtos.ReviewWithdrawalRequest request);
}
