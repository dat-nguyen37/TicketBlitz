package com.ticketblitz.orderpayment.service;

import com.ticketblitz.orderpayment.dto.WalletDtos;

public interface AnalyticsService {

    WalletDtos.AnalyticsSummaryResponse getSummary();
}
