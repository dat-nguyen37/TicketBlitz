package com.ticketblitz.orderpayment.dto;

import com.ticketblitz.orderpayment.domain.WalletTransactionType;
import com.ticketblitz.orderpayment.domain.WithdrawalStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class WalletDtos {

    private WalletDtos() {
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WalletResponse {
        private UUID id;
        private UUID userId;
        private BigDecimal balance;
        private String currency;
        private Instant updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WalletTransactionResponse {
        private UUID id;
        private WalletTransactionType type;
        private BigDecimal amount;
        private BigDecimal balanceBefore;
        private BigDecimal balanceAfter;
        private String referenceId;
        private String description;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateWithdrawalRequest {
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "50000.00", message = "Minimum withdrawal amount is 50,000 VND")
        private BigDecimal amount;

        @NotBlank(message = "Bank name is required")
        private String bankName;

        @NotBlank(message = "Bank account number is required")
        private String bankAccountNumber;

        @NotBlank(message = "Bank account name is required")
        private String bankAccountName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReviewWithdrawalRequest {
        private String adminNote;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WithdrawalResponse {
        private UUID id;
        private UUID userId;
        private UUID walletId;
        private BigDecimal amount;
        private String bankName;
        private String bankAccountNumber;
        private String bankAccountName;
        private WithdrawalStatus status;
        private String adminNote;
        private UUID reviewedBy;
        private Instant reviewedAt;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalyticsSummaryResponse {
        private BigDecimal totalRevenue;
        private long totalOrders;
        private long paidOrders;
        private long refundedOrders;
        private long pendingWithdrawals;
    }
}
