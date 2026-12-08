package com.example.loyalty.dto;

import java.time.LocalDateTime;

public record PointExpirationItem(
        Long pointLotId,
        Long customerId,
        long expiredPoints,
        LocalDateTime expiredAt
) {
}
