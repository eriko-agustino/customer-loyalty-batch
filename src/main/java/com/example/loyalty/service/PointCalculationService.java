package com.example.loyalty.service;

import com.example.loyalty.dto.PointCalculationItem;
import com.example.loyalty.entity.Customer;
import com.example.loyalty.entity.PointLot;
import com.example.loyalty.entity.PointTransaction;
import com.example.loyalty.entity.PurchaseTransaction;
import com.example.loyalty.enums.PointTransactionType;
import com.example.loyalty.enums.PurchaseStatus;
import com.example.loyalty.exception.CustomerNotFoundException;
import com.example.loyalty.repository.CustomerRepository;
import com.example.loyalty.repository.PointLotRepository;
import com.example.loyalty.repository.PointTransactionRepository;
import com.example.loyalty.repository.PurchaseTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class PointCalculationService {

    private static final BigDecimal YEN_PER_POINT = BigDecimal.valueOf(100);
    private static final int EXPIRATION_MONTHS = 12;

    private final CustomerRepository customerRepository;
    private final PurchaseTransactionRepository purchaseTransactionRepository;
    private final PointLotRepository pointLotRepository;
    private final PointTransactionRepository pointTransactionRepository;
    private final Clock clock;

    public PointCalculationService(
            CustomerRepository customerRepository,
            PurchaseTransactionRepository purchaseTransactionRepository,
            PointLotRepository pointLotRepository,
            PointTransactionRepository pointTransactionRepository,
            Clock clock
    ) {
        this.customerRepository = customerRepository;
        this.purchaseTransactionRepository = purchaseTransactionRepository;
        this.pointLotRepository = pointLotRepository;
        this.pointTransactionRepository = pointTransactionRepository;
        this.clock = clock;
    }

    /**
     * Calculates loyalty points using floor(totalAmount / 100).
     */
    public long calculatePoints(BigDecimal totalAmount) {
        if (totalAmount == null || totalAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Total amount must be non-null and non-negative");
        }
        return totalAmount.divideToIntegralValue(YEN_PER_POINT).longValueExact();
    }

    public PointCalculationItem preparePointCalculation(PurchaseTransaction purchaseTransaction) {
        if (purchaseTransaction.getStatus() != PurchaseStatus.COMPLETED || purchaseTransaction.isPointsProcessed()) {
            return null;
        }
        long earnedPoints = calculatePoints(purchaseTransaction.getTotalAmount());
        LocalDateTime earnedAt = LocalDateTime.now(clock);
        LocalDateTime expiresAt = earnedAt.plusMonths(EXPIRATION_MONTHS);

        return new PointCalculationItem(
                purchaseTransaction.getId(),
                purchaseTransaction.getCustomer().getId(),
                earnedPoints,
                earnedAt,
                expiresAt
        );
    }

    @Transactional
    public void applyPointCalculation(PointCalculationItem item) {
        PurchaseTransaction purchaseTx = purchaseTransactionRepository.findById(item.purchaseTransactionId())
                .orElseThrow(() -> new IllegalStateException(
                        "PurchaseTransaction not found with id: " + item.purchaseTransactionId()));

        if (purchaseTx.getStatus() != PurchaseStatus.COMPLETED || purchaseTx.isPointsProcessed()) {
            return;
        }

        purchaseTx.setPointsProcessed(true);
        purchaseTransactionRepository.save(purchaseTx);

        if (item.earnedPoints() <= 0) {
            return;
        }

        if (pointLotRepository.existsBySourcePurchaseTransactionId(purchaseTx.getId())
                || pointTransactionRepository.existsByPurchaseTransactionIdAndType(
                        purchaseTx.getId(), PointTransactionType.EARN)) {
            return;
        }

        Customer customer = customerRepository.findByIdForUpdate(item.customerId())
                .orElseThrow(() -> new CustomerNotFoundException(item.customerId()));

        customer.setTotalPoints(customer.getTotalPoints() + item.earnedPoints());
        customerRepository.save(customer);

        PointLot pointLot = new PointLot(
                customer,
                purchaseTx,
                item.earnedPoints(),
                item.earnedPoints(),
                item.expiresAt(),
                item.earnedAt()
        );
        pointLotRepository.save(pointLot);

        PointTransaction ledgerEntry = new PointTransaction(
                customer,
                purchaseTx,
                item.earnedPoints(),
                PointTransactionType.EARN,
                item.earnedAt()
        );
        pointTransactionRepository.save(ledgerEntry);
    }
}
