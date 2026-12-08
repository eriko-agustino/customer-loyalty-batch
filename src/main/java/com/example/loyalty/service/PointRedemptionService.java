package com.example.loyalty.service;

import com.example.loyalty.dto.RedemptionResult;
import com.example.loyalty.entity.Customer;
import com.example.loyalty.entity.PointLot;
import com.example.loyalty.entity.PointTransaction;
import com.example.loyalty.enums.PointTransactionType;
import com.example.loyalty.exception.CustomerNotFoundException;
import com.example.loyalty.exception.InsufficientPointsException;
import com.example.loyalty.exception.InvalidRedemptionException;
import com.example.loyalty.repository.CustomerRepository;
import com.example.loyalty.repository.PointLotRepository;
import com.example.loyalty.repository.PointTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class PointRedemptionService {

    private final CustomerRepository customerRepository;
    private final PointLotRepository pointLotRepository;
    private final PointTransactionRepository pointTransactionRepository;
    private final Clock clock;

    public PointRedemptionService(
            CustomerRepository customerRepository,
            PointLotRepository pointLotRepository,
            PointTransactionRepository pointTransactionRepository,
            Clock clock
    ) {
        this.customerRepository = customerRepository;
        this.pointLotRepository = pointLotRepository;
        this.pointTransactionRepository = pointTransactionRepository;
        this.clock = clock;
    }

    /**
     * Atomically redeems loyalty points in FIFO expiration order (100 points = ¥100 discount).
     */
    @Transactional
    public RedemptionResult redeemPoints(Long customerId, long pointsToRedeem) {
        if (customerId == null) {
            throw new InvalidRedemptionException("Customer ID must not be null");
        }
        if (pointsToRedeem <= 0) {
            throw new InvalidRedemptionException("Points to redeem must be greater than zero");
        }

        Customer customer = customerRepository.findByIdForUpdate(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));

        List<PointLot> availableLots = pointLotRepository.findAvailableLotsForUpdateOrderByFifo(customerId);
        long availablePoints = availableLots.stream()
                .mapToLong(PointLot::getRemainingPoints)
                .sum();

        if (availablePoints < pointsToRedeem) {
            throw new InsufficientPointsException(pointsToRedeem, availablePoints);
        }

        long remainingToDeduct = pointsToRedeem;
        for (PointLot lot : availableLots) {
            if (remainingToDeduct == 0) {
                break;
            }
            long lotRemaining = lot.getRemainingPoints();
            long deduction = Math.min(remainingToDeduct, lotRemaining);
            lot.setRemainingPoints(lotRemaining - deduction);
            remainingToDeduct -= deduction;
        }
        pointLotRepository.saveAll(availableLots);

        long remainingBalance = availablePoints - pointsToRedeem;
        customer.setTotalPoints(remainingBalance);
        customerRepository.save(customer);

        PointTransaction redeemTx = new PointTransaction(
                customer,
                null,
                -pointsToRedeem,
                PointTransactionType.REDEEM,
                LocalDateTime.now(clock)
        );
        pointTransactionRepository.save(redeemTx);

        // 100 points = ¥100 discount (¥1.00 per point)
        BigDecimal discountAmount = BigDecimal.valueOf(pointsToRedeem).setScale(2, RoundingMode.HALF_UP);

        return new RedemptionResult(customerId, pointsToRedeem, discountAmount, remainingBalance);
    }
}
