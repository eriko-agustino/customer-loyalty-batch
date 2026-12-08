package com.example.loyalty.dto;

import java.time.LocalDateTime;

public record PointCalculationItem(
        Long purchaseTransactionId,
        Long customerId,
        long earnedPoints,
        LocalDateTime earnedAt,
        LocalDateTime expiresAt
) {
}
