package com.ticketblitz.orderpayment.service.impl;

import com.ticketblitz.orderpayment.domain.OrderStatus;
import com.ticketblitz.orderpayment.domain.WithdrawalStatus;
import com.ticketblitz.orderpayment.dto.WalletDtos;
import com.ticketblitz.orderpayment.repository.OrderRepository;
import com.ticketblitz.orderpayment.repository.WithdrawalRequestRepository;
import com.ticketblitz.orderpayment.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AnalyticsServiceImpl implements AnalyticsService {

    private final OrderRepository orderRepository;
    private final WithdrawalRequestRepository withdrawalRequestRepository;

    @Override
    @Transactional(readOnly = true)
    public WalletDtos.AnalyticsSummaryResponse getSummary() {
        List<OrderStatus> revenueStatuses = List.of(OrderStatus.PAID, OrderStatus.ISSUED);
        BigDecimal totalRevenue = orderRepository.sumTotalAmountByStatusIn(revenueStatuses);
        long totalOrders = orderRepository.count();
        long paidOrders = orderRepository.countByStatusIn(revenueStatuses);
        long refundedOrders = orderRepository.countByStatusIn(List.of(OrderStatus.REFUNDED));
        long pendingWithdrawals = withdrawalRequestRepository.countByStatus(WithdrawalStatus.PENDING);

        return WalletDtos.AnalyticsSummaryResponse.builder()
                .totalRevenue(totalRevenue)
                .totalOrders(totalOrders)
                .paidOrders(paidOrders)
                .refundedOrders(refundedOrders)
                .pendingWithdrawals(pendingWithdrawals)
                .build();
    }
}
