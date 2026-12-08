package com.example.loyalty.report;

import java.nio.file.Path;

public interface ReportStorageService {

    /**
     * Stores the generated CSV report (locally or in Amazon S3) and returns the stored location URI/path.
     */
    String storeReport(Path localCsvFile, String objectKey);
}
