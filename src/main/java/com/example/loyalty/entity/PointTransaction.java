package com.example.loyalty.entity;

import com.example.loyalty.enums.PointTransactionType;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * Append-only ledger of all point movements.
 * Positive points represent additions (EARN / positive ADJUSTMENT);
 * negative points represent deductions (REDEEM / EXPIRE / negative ADJUSTMENT).
 */
@Entity
@Table(
        name = "point_transaction",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_point_tx_purchase_type", columnNames = {"purchase_transaction_id", "type"})
        },
        indexes = {
                @Index(name = "idx_point_tx_customer", columnList = "customer_id"),
                @Index(name = "idx_point_tx_type", columnList = "type"),
                @Index(name = "idx_point_tx_created_at", columnList = "created_at")
        }
)
public class PointTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "customer_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_point_tx_customer")
    )
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "purchase_transaction_id",
            foreignKey = @ForeignKey(name = "fk_point_tx_purchase_tx")
    )
    private PurchaseTransaction purchaseTransaction;

    @Column(name = "points", nullable = false)
    private long points;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private PointTransactionType type;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected PointTransaction() {
    }

    public PointTransaction(
            Customer customer,
            PurchaseTransaction purchaseTransaction,
            long points,
            PointTransactionType type,
            LocalDateTime createdAt
    ) {
        this.customer = customer;
        this.purchaseTransaction = purchaseTransaction;
        this.points = points;
        this.type = type;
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

    public PurchaseTransaction getPurchaseTransaction() {
        return purchaseTransaction;
    }

    public long getPoints() {
        return points;
    }

    public PointTransactionType getType() {
        return type;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
