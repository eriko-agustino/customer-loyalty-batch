package com.example.loyalty.dto;

import java.time.LocalDateTime;

public record LoyaltyReportDto(
        long totalCustomers,
        long totalCompletedPurchases,
        long totalPointsEarned,
        long totalPointsRedeemed,
        long totalPointsExpired,
        long currentOutstandingPoints,
        LocalDateTime reportGeneratedAt
) {
}
