package com.ticketblitz.orderpayment.controller;

import com.ticketblitz.common.dto.ApiResponse;
import com.ticketblitz.orderpayment.dto.WalletDtos;
import com.ticketblitz.orderpayment.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/analytics")
@RequiredArgsConstructor
public class AdminAnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/summary")
    public ApiResponse<WalletDtos.AnalyticsSummaryResponse> summary() {
        return ApiResponse.ok(analyticsService.getSummary());
    }
}
