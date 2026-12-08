package com.example.loyalty.repository;

import com.example.loyalty.entity.PurchaseTransaction;
import com.example.loyalty.enums.PurchaseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PurchaseTransactionRepository extends JpaRepository<PurchaseTransaction, Long> {

    Page<PurchaseTransaction> findByStatusAndPointsProcessedFalseOrderByIdAsc(PurchaseStatus status, Pageable pageable);

    List<PurchaseTransaction> findByStatusAndPointsProcessedFalseOrderByIdAsc(PurchaseStatus status);

    @Query("SELECT COUNT(p) FROM PurchaseTransaction p WHERE p.status = :status")
    long countByStatus(@Param("status") PurchaseStatus status);
}
