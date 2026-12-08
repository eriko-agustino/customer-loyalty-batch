package com.example.loyalty.service;

import com.example.loyalty.dto.RedemptionResult;
import com.example.loyalty.entity.Customer;
import com.example.loyalty.entity.PointLot;
import com.example.loyalty.entity.PurchaseTransaction;
import com.example.loyalty.enums.PointTransactionType;
import com.example.loyalty.enums.PurchaseStatus;
import com.example.loyalty.exception.InsufficientPointsException;
import com.example.loyalty.repository.BatchExecutionLogRepository;
import com.example.loyalty.repository.CustomerRepository;
import com.example.loyalty.repository.PointLotRepository;
import com.example.loyalty.repository.PointTransactionRepository;
import com.example.loyalty.repository.PurchaseTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class PointRedemptionServiceIntegrationTest {

    @Autowired
    private PointRedemptionService pointRedemptionService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private PurchaseTransactionRepository purchaseTransactionRepository;

    @Autowired
    private PointLotRepository pointLotRepository;

    @Autowired
    private PointTransactionRepository pointTransactionRepository;

    @Autowired
    private BatchExecutionLogRepository batchExecutionLogRepository;

    @BeforeEach
    void cleanDatabase() {
        batchExecutionLogRepository.deleteAll();
        pointTransactionRepository.deleteAll();
        pointLotRepository.deleteAll();
        purchaseTransactionRepository.deleteAll();
        customerRepository.deleteAll();
    }

    @Test
    void redeemPoints_consumesOldestExpiringLotsFirst_fifo() {
        Customer customer = customerRepository.save(
                new Customer("Taro", "fifo@example.com", 150L, LocalDateTime.now()));

        PurchaseTransaction tx1 = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("5000.00"), PurchaseStatus.COMPLETED, LocalDateTime.now().minusMonths(10), true));
        PurchaseTransaction tx2 = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("10000.00"), PurchaseStatus.COMPLETED, LocalDateTime.now().minusMonths(2), true));

        PointLot olderExpiringLot = pointLotRepository.save(new PointLot(
                customer, tx1, 50L, 50L, LocalDateTime.now().plusMonths(2), LocalDateTime.now().minusMonths(10)));
        PointLot newerExpiringLot = pointLotRepository.save(new PointLot(
                customer, tx2, 100L, 100L, LocalDateTime.now().plusMonths(10), LocalDateTime.now().minusMonths(2)));

        RedemptionResult result = pointRedemptionService.redeemPoints(customer.getId(), 100L);

        assertThat(result.redeemedPoints()).isEqualTo(100L);
        assertThat(result.discountAmount()).isEqualByComparingTo("100.00");
        assertThat(result.remainingBalance()).isEqualTo(50L);

        assertThat(pointLotRepository.findById(olderExpiringLot.getId()).orElseThrow().getRemainingPoints()).isZero();
        assertThat(pointLotRepository.findById(newerExpiringLot.getId()).orElseThrow().getRemainingPoints()).isEqualTo(50L);
        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalPoints()).isEqualTo(50L);
        assertThat(pointTransactionRepository.sumAbsolutePointsByType(PointTransactionType.REDEEM)).isEqualTo(100L);
    }

    @Test
    void redeemPoints_exceedingAvailableBalance_throwsExceptionAndLeavesBalanceUnchanged() {
        Customer customer = customerRepository.save(
                new Customer("Hanako", "exceed@example.com", 40L, LocalDateTime.now()));
        PurchaseTransaction tx = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("4000.00"), PurchaseStatus.COMPLETED, LocalDateTime.now(), true));
        pointLotRepository.save(new PointLot(
                customer, tx, 40L, 40L, LocalDateTime.now().plusMonths(12), LocalDateTime.now()));

        assertThatThrownBy(() -> pointRedemptionService.redeemPoints(customer.getId(), 50L))
                .isInstanceOf(InsufficientPointsException.class);

        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalPoints()).isEqualTo(40L);
        assertThat(pointLotRepository.sumRemainingPointsByCustomerId(customer.getId())).isEqualTo(40L);
    }

    @Test
    void redeemPoints_concurrentRequests_neverProduceNegativeBalance() throws Exception {
        Customer customer = customerRepository.save(
                new Customer("Kenji", "concurrent@example.com", 100L, LocalDateTime.now()));
        PurchaseTransaction tx = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("10000.00"), PurchaseStatus.COMPLETED, LocalDateTime.now(), true));
        pointLotRepository.save(new PointLot(
                customer, tx, 100L, 100L, LocalDateTime.now().plusMonths(12), LocalDateTime.now()));

        int threads = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger insufficientCount = new AtomicInteger(0);

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await();
                try {
                    pointRedemptionService.redeemPoints(customer.getId(), 60L);
                    successCount.incrementAndGet();
                } catch (InsufficientPointsException ex) {
                    insufficientCount.incrementAndGet();
                }
                return null;
            }));
        }

        readyLatch.await();
        startLatch.countDown();
        for (Future<?> future : futures) {
            future.get();
        }
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(insufficientCount.get()).isEqualTo(4);
        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalPoints()).isEqualTo(40L);
        assertThat(pointLotRepository.sumRemainingPointsByCustomerId(customer.getId())).isEqualTo(40L);
    }
}
