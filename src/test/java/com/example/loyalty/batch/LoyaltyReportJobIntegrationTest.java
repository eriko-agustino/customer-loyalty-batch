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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class LoyaltyReportJobIntegrationTest {

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    @Qualifier("loyaltyReportJob")
    private Job loyaltyReportJob;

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
    void loyaltyReportJob_generatesCsvWithExpectedMetrics() throws Exception {
        Customer customer = customerRepository.save(
                new Customer("Taro", "report@example.com", 70L, LocalDateTime.now()));
        PurchaseTransaction tx = purchaseTransactionRepository.save(new PurchaseTransaction(
                customer, new BigDecimal("10000.00"), PurchaseStatus.COMPLETED, LocalDateTime.now(), true));
        pointLotRepository.save(new PointLot(
                customer, tx, 100L, 70L, LocalDateTime.now().plusMonths(12), LocalDateTime.now()));
        pointTransactionRepository.save(new PointTransaction(
                customer, tx, 100L, PointTransactionType.EARN, LocalDateTime.now()));
        pointTransactionRepository.save(new PointTransaction(
                customer, null, -20L, PointTransactionType.REDEEM, LocalDateTime.now()));
        pointTransactionRepository.save(new PointTransaction(
                customer, null, -10L, PointTransactionType.EXPIRE, LocalDateTime.now()));

        JobParameters params = new JobParametersBuilder()
                .addLong("runId", System.nanoTime())
                .toJobParameters();

        JobExecution execution = jobLauncher.run(loyaltyReportJob, params);
        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);

        Path reportDir = Path.of("target/test-reports");
        assertThat(Files.exists(reportDir)).isTrue();
        Path latestCsv;
        try (Stream<Path> files = Files.list(reportDir)) {
            latestCsv = files
                    .filter(p -> p.getFileName().toString().startsWith("loyalty-report-") && p.toString().endsWith(".csv"))
                    .max(Comparator.comparingLong(p -> p.toFile().lastModified()))
                    .orElseThrow();
        }

        String csvContent = Files.readString(latestCsv);
        assertThat(csvContent).contains("total_customers,total_completed_purchases,total_points_earned,total_points_redeemed,total_points_expired,current_outstanding_points,report_generated_at");
        assertThat(csvContent).contains("1,1,100,20,10,70,");
    }
}
