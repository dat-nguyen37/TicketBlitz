package com.ticketblitz.orderpayment.controller;

import com.ticketblitz.common.dto.ApiResponse;
import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.common.trace.TraceConstants;
import com.ticketblitz.orderpayment.domain.WithdrawalStatus;
import com.ticketblitz.orderpayment.dto.WalletDtos;
import com.ticketblitz.orderpayment.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/withdrawals")
@RequiredArgsConstructor
public class AdminWithdrawalController {

    private final WalletService walletService;

    @GetMapping
    public ApiResponse<PageResponse<WalletDtos.WithdrawalResponse>> listWithdrawals(
            @RequestParam(required = false) WithdrawalStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(walletService.getAdminWithdrawals(status, page, size, sort));
    }

    @PostMapping("/{withdrawalId}/approve")
    public ApiResponse<WalletDtos.WithdrawalResponse> approve(
            @PathVariable UUID withdrawalId,
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID adminId,
            @RequestBody(required = false) WalletDtos.ReviewWithdrawalRequest request) {
        return ApiResponse.ok("Withdrawal approved", walletService.approveWithdrawal(withdrawalId, adminId, request));
    }

    @PostMapping("/{withdrawalId}/reject")
    public ApiResponse<WalletDtos.WithdrawalResponse> reject(
            @PathVariable UUID withdrawalId,
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID adminId,
            @RequestBody(required = false) WalletDtos.ReviewWithdrawalRequest request) {
        return ApiResponse.ok("Withdrawal rejected and funds returned", walletService.rejectWithdrawal(withdrawalId, adminId, request));
    }
}
