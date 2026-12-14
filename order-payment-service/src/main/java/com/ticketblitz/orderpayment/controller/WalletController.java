package com.ticketblitz.orderpayment.controller;

import com.ticketblitz.common.dto.ApiResponse;
import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.common.trace.TraceConstants;
import com.ticketblitz.orderpayment.dto.WalletDtos;
import com.ticketblitz.orderpayment.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @GetMapping
    public ApiResponse<WalletDtos.WalletResponse> getWallet(
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId) {
        return ApiResponse.ok(walletService.getUserWallet(userId));
    }

    @GetMapping("/transactions")
    public ApiResponse<PageResponse<WalletDtos.WalletTransactionResponse>> getTransactions(
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(walletService.getWalletTransactions(userId, page, size, sort));
    }

    @PostMapping("/withdrawals")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WalletDtos.WithdrawalResponse> requestWithdrawal(
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId,
            @Valid @RequestBody WalletDtos.CreateWithdrawalRequest request) {
        return ApiResponse.ok("Withdrawal request submitted", walletService.requestWithdrawal(userId, request));
    }

    @GetMapping("/withdrawals")
    public ApiResponse<PageResponse<WalletDtos.WithdrawalResponse>> getWithdrawals(
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(walletService.getUserWithdrawals(userId, page, size, sort));
    }
}
