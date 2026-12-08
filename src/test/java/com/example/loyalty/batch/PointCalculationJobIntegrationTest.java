package com.example.loyalty.batch;

import com.example.loyalty.dto.PointCalculationItem;
import com.example.loyalty.entity.Customer;
import com.example.loyalty.entity.PointLot;
import com.example.loyalty.entity.PurchaseTransaction;
import com.example.loyalty.enums.PointTransactionType;
import com.example.loyalty.enums.PurchaseStatus;
import com.example.loyalty.repository.BatchExecutionLogRepository;
import com.example.loyalty.repository.CustomerRepository;
import com.example.loyalty.repository.PointLotRepository;
import com.example.loyalty.repository.PointTransactionRepository;
import com.example.loyalty.repository.PurchaseTransactionRepository;
import com.example.loyalty.service.PointCalculationService;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;

@SpringBootTest
@ActiveProfiles("test")
class PointCalculationJobIntegrationTest {

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    @Qualifier("pointCalculationJob")
    private Job pointCalculationJob;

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

    @MockitoSpyBean
    private PointCalculationService pointCalculationService;

    @BeforeEach
    void cleanDatabase() {
        reset(pointCalculationService);
        batchExecutionLogRepository.deleteAll();
        pointTransactionRepository.deleteAll();
        pointLotRepository.deleteAll();
        purchaseTransactionRepository.deleteAll();
        customerRepository.deleteAll();
    }

    @Test
    void pointCalculationJob_processesCompletedAndIgnoresCancelledAndZeroPointPurchases() throws Exception {
        Customer customer = customerRepository.save(
                new Customer("Taro", "taro@example.com", 0L, LocalDateTime.now()));

        PurchaseTransaction tx1250 = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("1250.00"), PurchaseStatus.COMPLETED, LocalDateTime.now().minusDays(1), false));
        PurchaseTransaction tx1999 = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("1999.00"), PurchaseStatus.COMPLETED, LocalDateTime.now().minusDays(1), false));
        PurchaseTransaction tx99 = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("99.00"), PurchaseStatus.COMPLETED, LocalDateTime.now().minusDays(1), false));
        PurchaseTransaction txCancelled = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("5000.00"), PurchaseStatus.CANCELLED, LocalDateTime.now().minusDays(1), false));

        JobParameters params = new JobParametersBuilder()
                .addLong("runId", System.nanoTime())
                .toJobParameters();

        JobExecution execution = jobLauncher.run(pointCalculationJob, params);
        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);

        Customer updatedCustomer = customerRepository.findById(customer.getId()).orElseThrow();
        assertThat(updatedCustomer.getTotalPoints()).isEqualTo(31L); // 12 + 19

        List<PointLot> lots = pointLotRepository.findAll();
        assertThat(lots).hasSize(2);
        assertThat(pointLotRepository.existsBySourcePurchaseTransactionId(tx1250.getId())).isTrue();
        assertThat(pointLotRepository.existsBySourcePurchaseTransactionId(tx1999.getId())).isTrue();
        assertThat(pointLotRepository.existsBySourcePurchaseTransactionId(tx99.getId())).isFalse();
        assertThat(pointLotRepository.existsBySourcePurchaseTransactionId(txCancelled.getId())).isFalse();

        assertThat(purchaseTransactionRepository.findById(tx99.getId()).orElseThrow().isPointsProcessed()).isTrue();
        assertThat(purchaseTransactionRepository.findById(txCancelled.getId()).orElseThrow().isPointsProcessed()).isFalse();

        // Re-running with new JobParameters must not duplicate points
        JobParameters secondParams = new JobParametersBuilder()
                .addLong("runId", System.nanoTime())
                .toJobParameters();
        JobExecution secondRun = jobLauncher.run(pointCalculationJob, secondParams);
        assertThat(secondRun.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalPoints()).isEqualTo(31L);
        assertThat(pointLotRepository.findAll()).hasSize(2);
        assertThat(pointTransactionRepository.findAll()).hasSize(2);
    }

    @Test
    void samePurchaseTransactionCannotEarnPointsTwice() {
        Customer customer = customerRepository.save(
                new Customer("Hanako", "hanako@example.com", 0L, LocalDateTime.now()));
        PurchaseTransaction tx = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("1200.00"), PurchaseStatus.COMPLETED, LocalDateTime.now(), false));

        PointCalculationItem item = new PointCalculationItem(
                tx.getId(), customer.getId(), 12L, LocalDateTime.now(), LocalDateTime.now().plusMonths(12));

        pointCalculationService.applyPointCalculation(item);
        pointCalculationService.applyPointCalculation(item);

        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalPoints()).isEqualTo(12L);
        assertThat(pointLotRepository.findAll()).hasSize(1);
        assertThat(pointTransactionRepository.findAll().stream()
                .filter(pt -> pt.getType() == PointTransactionType.EARN)
                .count()).isEqualTo(1);
    }

    @Test
    void failedBatchExecutionCanBeRestartedSafely() throws Exception {
        Customer customer = customerRepository.save(
                new Customer("Kenji", "kenji@example.com", 0L, LocalDateTime.now()));

        purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("1000.00"), PurchaseStatus.COMPLETED, LocalDateTime.now().minusDays(2), false));
        purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("2000.00"), PurchaseStatus.COMPLETED, LocalDateTime.now().minusDays(1), false));

        AtomicInteger counter = new AtomicInteger(0);
        doAnswer(invocation -> {
            if (counter.incrementAndGet() == 2) {
                throw new RuntimeException("Simulated transient failure");
            }
            return invocation.callRealMethod();
        }).when(pointCalculationService).applyPointCalculation(any(PointCalculationItem.class));

        JobParameters jobParams = new JobParametersBuilder()
                .addLong("runId", System.nanoTime())
                .toJobParameters();

        JobExecution failedExecution = jobLauncher.run(pointCalculationJob, jobParams);
        assertThat(failedExecution.getStatus()).isEqualTo(BatchStatus.FAILED);
        // Chunk rolled back on failure, so 0 points committed
        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalPoints()).isZero();

        // Clear simulated failure and restart with the same JobParameters
        reset(pointCalculationService);
        JobExecution restartedExecution = jobLauncher.run(pointCalculationJob, jobParams);
        assertThat(restartedExecution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalPoints()).isEqualTo(30L);
        assertThat(pointLotRepository.findAll()).hasSize(2);
    }
}
