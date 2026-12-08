package com.example.loyalty.service;

import com.example.loyalty.dto.PointExpirationItem;
import com.example.loyalty.entity.Customer;
import com.example.loyalty.entity.PointLot;
import com.example.loyalty.entity.PointTransaction;
import com.example.loyalty.enums.PointTransactionType;
import com.example.loyalty.exception.CustomerNotFoundException;
import com.example.loyalty.repository.CustomerRepository;
import com.example.loyalty.repository.PointLotRepository;
import com.example.loyalty.repository.PointTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class PointExpirationService {

    private final PointLotRepository pointLotRepository;
    private final CustomerRepository customerRepository;
    private final PointTransactionRepository pointTransactionRepository;
    private final Clock clock;

    public PointExpirationService(
            PointLotRepository pointLotRepository,
            CustomerRepository customerRepository,
            PointTransactionRepository pointTransactionRepository,
            Clock clock
    ) {
        this.pointLotRepository = pointLotRepository;
        this.customerRepository = customerRepository;
        this.pointTransactionRepository = pointTransactionRepository;
        this.clock = clock;
    }

    public PointExpirationItem prepareExpiration(PointLot lot) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (lot.getRemainingPoints() <= 0 || lot.getExpiresAt().isAfter(now)) {
            return null;
        }
        return new PointExpirationItem(
                lot.getId(),
                lot.getCustomer().getId(),
                lot.getRemainingPoints(),
                now
        );
    }

    @Transactional
    public void expireLot(PointExpirationItem item) {
        PointLot lot = pointLotRepository.findById(item.pointLotId())
                .orElseThrow(() -> new IllegalStateException("PointLot not found with id: " + item.pointLotId()));

        if (lot.getRemainingPoints() <= 0 || lot.getExpiresAt().isAfter(item.expiredAt())) {
            return;
        }

        long pointsToExpire = lot.getRemainingPoints();
        lot.setRemainingPoints(0L);
        pointLotRepository.save(lot);

        Customer customer = customerRepository.findByIdForUpdate(item.customerId())
                .orElseThrow(() -> new CustomerNotFoundException(item.customerId()));

        long updatedBalance = Math.max(0L, customer.getTotalPoints() - pointsToExpire);
        customer.setTotalPoints(updatedBalance);
        customerRepository.save(customer);

        PointTransaction expireTx = new PointTransaction(
                customer,
                null,
                -pointsToExpire,
                PointTransactionType.EXPIRE,
                item.expiredAt()
        );
        pointTransactionRepository.save(expireTx);
    }
}
