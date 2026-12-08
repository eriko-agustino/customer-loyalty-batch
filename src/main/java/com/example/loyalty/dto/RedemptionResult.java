package com.example.loyalty.dto;

import java.math.BigDecimal;

public record RedemptionResult(
        Long customerId,
        long redeemedPoints,
        BigDecimal discountAmount,
        long remainingBalance
) {
}
