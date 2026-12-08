package com.example.loyalty.batch;

import com.example.loyalty.entity.Customer;
import com.example.loyalty.entity.PointLot;
import com.example.loyalty.entity.PointTransaction;
import com.example.loyalty.entity.PurchaseTransaction;
import com.example.loyalty.enums.PointTransactionType;
import com.example.loyalty.enums.PurchaseStatus;
import com.example.loyalty.repository.BatchExecutionLogRepository;
import com.example.loyalty.repository.CustomerRepository;
import com.example.loyalty.repository.PointLotRepository;
import com.example.loyalty.repository.PointTransactionRepository;
import com.example.loyalty.repository.PurchaseTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class PointExpirationJobIntegrationTest {

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    @Qualifier("pointExpirationJob")
    private Job pointExpirationJob;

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
    void pointExpirationJob_expiresOnlyExpiredRemainingPoints() throws Exception {
        Customer customer = customerRepository.save(
                new Customer("Taro", "taro-exp@example.com", 110L, LocalDateTime.now().minusMonths(13)));

        PurchaseTransaction oldPurchase = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("10000.00"), PurchaseStatus.COMPLETED, LocalDateTime.now().minusMonths(13), true));
        PurchaseTransaction recentPurchase = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("5000.00"), PurchaseStatus.COMPLETED, LocalDateTime.now().minusMonths(2), true));

        // Expired lot: 100 original, 60 remaining (40 already redeemed)
        PointLot expiredLot = pointLotRepository.save(new PointLot(
                customer, oldPurchase, 100L, 60L, LocalDateTime.now().minusDays(1), LocalDateTime.now().minusMonths(12).minusDays(1)));
        // Active lot: 50 remaining, expires in 10 months
        PointLot activeLot = pointLotRepository.save(new PointLot(
                customer, recentPurchase, 50L, 50L, LocalDateTime.now().plusMonths(10), LocalDateTime.now().minusMonths(2)));

        JobParameters params = new JobParametersBuilder()
                .addLong("runId", System.nanoTime())
                .toJobParameters();

        JobExecution execution = jobLauncher.run(pointExpirationJob, params);
        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);

        assertThat(pointLotRepository.findById(expiredLot.getId()).orElseThrow().getRemainingPoints()).isZero();
        assertThat(pointLotRepository.findById(activeLot.getId()).orElseThrow().getRemainingPoints()).isEqualTo(50L);
        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalPoints()).isEqualTo(50L);

        List<PointTransaction> expireTxs = pointTransactionRepository.findAll().stream()
                .filter(pt -> pt.getType() == PointTransactionType.EXPIRE)
                .toList();
        assertThat(expireTxs).hasSize(1);
        assertThat(expireTxs.get(0).getPoints()).isEqualTo(-60L);

        // Re-running expiration must not expire the same points twice
        JobParameters secondParams = new JobParametersBuilder()
                .addLong("runId", System.nanoTime())
                .toJobParameters();
        JobExecution secondRun = jobLauncher.run(pointExpirationJob, secondParams);
        assertThat(secondRun.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalPoints()).isEqualTo(50L);
        assertThat(pointTransactionRepository.findAll().stream()
                .filter(pt -> pt.getType() == PointTransactionType.EXPIRE)
                .count()).isEqualTo(1);
    }
}
