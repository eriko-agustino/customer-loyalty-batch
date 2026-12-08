package com.example.loyalty.report;

import com.example.loyalty.dto.LoyaltyReportDto;
import com.example.loyalty.enums.PointTransactionType;
import com.example.loyalty.enums.PurchaseStatus;
import com.example.loyalty.repository.CustomerRepository;
import com.example.loyalty.repository.PointLotRepository;
import com.example.loyalty.repository.PointTransactionRepository;
import com.example.loyalty.repository.PurchaseTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class LoyaltyReportService {

    private static final Logger log = LoggerFactory.getLogger(LoyaltyReportService.class);
    private static final DateTimeFormatter FILE_TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter ISO_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final CustomerRepository customerRepository;
    private final PurchaseTransactionRepository purchaseTransactionRepository;
    private final PointTransactionRepository pointTransactionRepository;
    private final PointLotRepository pointLotRepository;
    private final ReportStorageService reportStorageService;
    private final Clock clock;
    private final Path outputDir;

    public LoyaltyReportService(
            CustomerRepository customerRepository,
            PurchaseTransactionRepository purchaseTransactionRepository,
            PointTransactionRepository pointTransactionRepository,
            PointLotRepository pointLotRepository,
            ReportStorageService reportStorageService,
            Clock clock,
            @Value("${loyalty.report.output-dir:./reports}") String outputDir
    ) {
        this.customerRepository = customerRepository;
        this.purchaseTransactionRepository = purchaseTransactionRepository;
        this.pointTransactionRepository = pointTransactionRepository;
        this.pointLotRepository = pointLotRepository;
        this.reportStorageService = reportStorageService;
        this.clock = clock;
        this.outputDir = Path.of(outputDir);
    }

    @Transactional(readOnly = true)
    public LoyaltyReportDto generateReportSummary() {
        long totalCustomers = customerRepository.count();
        long totalCompletedPurchases = purchaseTransactionRepository.countByStatus(PurchaseStatus.COMPLETED);
        long totalPointsEarned = pointTransactionRepository.sumAbsolutePointsByType(PointTransactionType.EARN);
        long totalPointsRedeemed = pointTransactionRepository.sumAbsolutePointsByType(PointTransactionType.REDEEM);
        long totalPointsExpired = pointTransactionRepository.sumAbsolutePointsByType(PointTransactionType.EXPIRE);
        long currentOutstandingPoints = pointLotRepository.sumAllRemainingPoints();
        LocalDateTime generatedAt = LocalDateTime.now(clock);

        return new LoyaltyReportDto(
                totalCustomers,
                totalCompletedPurchases,
                totalPointsEarned,
                totalPointsRedeemed,
                totalPointsExpired,
                currentOutstandingPoints,
                generatedAt
        );
    }

    public Path exportReportToCsv(LoyaltyReportDto report, Path targetDirectory) throws IOException {
        Files.createDirectories(targetDirectory);
        String filename = "loyalty-report-" + report.reportGeneratedAt().format(FILE_TIMESTAMP_FORMAT) + ".csv";
        Path csvPath = targetDirectory.resolve(filename);

        String csvContent = String.join("\n",
                "total_customers,total_completed_purchases,total_points_earned,total_points_redeemed,total_points_expired,current_outstanding_points,report_generated_at",
                String.format("%d,%d,%d,%d,%d,%d,%s",
                        report.totalCustomers(),
                        report.totalCompletedPurchases(),
                        report.totalPointsEarned(),
                        report.totalPointsRedeemed(),
                        report.totalPointsExpired(),
                        report.currentOutstandingPoints(),
                        report.reportGeneratedAt().format(ISO_FORMAT))
        ) + "\n";

        Files.writeString(csvPath, csvContent, StandardCharsets.UTF_8);
        log.info("Exported loyalty report CSV to {}", csvPath.toAbsolutePath());
        return csvPath;
    }

    public String generateAndExportReport() throws IOException {
        LoyaltyReportDto summary = generateReportSummary();
        Path csvFile = exportReportToCsv(summary, outputDir);
        return reportStorageService.storeReport(csvFile, csvFile.getFileName().toString());
    }
}
