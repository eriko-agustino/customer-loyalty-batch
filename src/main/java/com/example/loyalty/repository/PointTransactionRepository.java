package com.example.loyalty.repository;

import com.example.loyalty.entity.PointTransaction;
import com.example.loyalty.enums.PointTransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PointTransactionRepository extends JpaRepository<PointTransaction, Long> {

    boolean existsByPurchaseTransactionIdAndType(Long purchaseTransactionId, PointTransactionType type);

    @Query("SELECT COALESCE(SUM(ABS(pt.points)), 0) FROM PointTransaction pt WHERE pt.type = :type")
    long sumAbsolutePointsByType(@Param("type") PointTransactionType type);
}
