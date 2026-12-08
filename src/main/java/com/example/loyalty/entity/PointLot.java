package com.example.loyalty.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "point_lot",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_point_lot_source_purchase", columnNames = "source_purchase_transaction_id")
        },
        indexes = {
                @Index(name = "idx_point_lot_customer_expires", columnList = "customer_id, remaining_points, expires_at"),
                @Index(name = "idx_point_lot_expires_remaining", columnList = "expires_at, remaining_points")
        }
)
public class PointLot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "customer_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_point_lot_customer")
    )
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "source_purchase_transaction_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_point_lot_purchase_tx")
    )
    private PurchaseTransaction sourcePurchaseTransaction;

    @Column(name = "original_points", nullable = false)
    private long originalPoints;

    @Column(name = "remaining_points", nullable = false)
    private long remainingPoints;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected PointLot() {
    }

    public PointLot(
            Customer customer,
            PurchaseTransaction sourcePurchaseTransaction,
            long originalPoints,
            long remainingPoints,
            LocalDateTime expiresAt,
            LocalDateTime createdAt
    ) {
        this.customer = customer;
        this.sourcePurchaseTransaction = sourcePurchaseTransaction;
        this.originalPoints = originalPoints;
        this.remainingPoints = remainingPoints;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public PurchaseTransaction getSourcePurchaseTransaction() {
        return sourcePurchaseTransaction;
    }

    public long getOriginalPoints() {
        return originalPoints;
    }

    public long getRemainingPoints() {
        return remainingPoints;
    }

    public void setRemainingPoints(long remainingPoints) {
        this.remainingPoints = remainingPoints;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
