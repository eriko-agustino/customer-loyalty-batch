package com.example.loyalty.entity;

import com.example.loyalty.enums.PurchaseStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "purchase_transaction",
        indexes = {
                @Index(name = "idx_purchase_tx_customer", columnList = "customer_id"),
                @Index(name = "idx_purchase_tx_status_processed", columnList = "status, points_processed"),
                @Index(name = "idx_purchase_tx_date", columnList = "transaction_date")
        }
)
public class PurchaseTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "customer_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_purchase_tx_customer")
    )
    private Customer customer;

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PurchaseStatus status;

    @Column(name = "transaction_date", nullable = false)
    private LocalDateTime transactionDate;

    @Column(name = "points_processed", nullable = false)
    private boolean pointsProcessed = false;

    protected PurchaseTransaction() {
    }

    public PurchaseTransaction(
            Customer customer,
            BigDecimal totalAmount,
            PurchaseStatus status,
            LocalDateTime transactionDate,
            boolean pointsProcessed
    ) {
        this.customer = customer;
        this.totalAmount = totalAmount;
        this.status = status;
        this.transactionDate = transactionDate;
        this.pointsProcessed = pointsProcessed;
    }

    public Long getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public PurchaseStatus getStatus() {
        return status;
    }

    public LocalDateTime getTransactionDate() {
        return transactionDate;
    }

    public boolean isPointsProcessed() {
        return pointsProcessed;
    }

    public void setPointsProcessed(boolean pointsProcessed) {
        this.pointsProcessed = pointsProcessed;
    }
}
