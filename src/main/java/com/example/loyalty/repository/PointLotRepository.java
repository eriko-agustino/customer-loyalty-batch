package com.example.loyalty.repository;

import com.example.loyalty.entity.PointLot;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PointLotRepository extends JpaRepository<PointLot, Long> {

    boolean existsBySourcePurchaseTransactionId(Long purchaseTransactionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT pl FROM PointLot pl
            WHERE pl.customer.id = :customerId
              AND pl.remainingPoints > 0
            ORDER BY pl.expiresAt ASC, pl.id ASC
            """)
    List<PointLot> findAvailableLotsForUpdateOrderByFifo(@Param("customerId") Long customerId);

    List<PointLot> findByCustomerIdAndRemainingPointsGreaterThanOrderByExpiresAtAscIdAsc(Long customerId, long minPoints);

    Page<PointLot> findByRemainingPointsGreaterThanAndExpiresAtLessThanEqualOrderByIdAsc(
            long minPoints,
            LocalDateTime cutoffTime,
            Pageable pageable
    );

    @Query("SELECT COALESCE(SUM(pl.remainingPoints), 0) FROM PointLot pl")
    long sumAllRemainingPoints();

    @Query("SELECT COALESCE(SUM(pl.remainingPoints), 0) FROM PointLot pl WHERE pl.customer.id = :customerId")
    long sumRemainingPointsByCustomerId(@Param("customerId") Long customerId);
}
