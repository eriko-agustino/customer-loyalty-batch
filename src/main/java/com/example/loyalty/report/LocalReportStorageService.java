package com.example.loyalty.report;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.nio.file.Path;

@Service
@ConditionalOnProperty(name = "loyalty.report.s3.enabled", havingValue = "false", matchIfMissing = true)
public class LocalReportStorageService implements ReportStorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalReportStorageService.class);

    @Override
    public String storeReport(Path localCsvFile, String objectKey) {
        String absolutePath = localCsvFile.toAbsolutePath().toString();
        log.info("S3 upload disabled; report retained locally at {}", absolutePath);
        return absolutePath;
    }
}
