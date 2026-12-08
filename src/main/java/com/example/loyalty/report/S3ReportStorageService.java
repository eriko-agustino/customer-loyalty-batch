package com.example.loyalty.report;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.nio.file.Path;

/**
 * Uploads generated CSV reports to Amazon S3 using the AWS Default Credentials Provider Chain
 * (IAM Task Role on AWS Batch/Fargate or environment variables).
 */
@Service
@ConditionalOnProperty(name = "loyalty.report.s3.enabled", havingValue = "true")
public class S3ReportStorageService implements ReportStorageService {

    private static final Logger log = LoggerFactory.getLogger(S3ReportStorageService.class);

    private final String bucket;
    private final String prefix;
    private final S3Client s3Client;

    public S3ReportStorageService(
            @Value("${loyalty.report.s3.bucket}") String bucket,
            @Value("${loyalty.report.s3.prefix:loyalty-reports}") String prefix,
            @Value("${loyalty.report.s3.region:ap-northeast-1}") String region
    ) {
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalStateException("loyalty.report.s3.bucket must be configured when S3 upload is enabled");
        }
        this.bucket = bucket;
        this.prefix = prefix;
        this.s3Client = S3Client.builder()
                .region(Region.of(region))
                .build();
    }

    @Override
    public String storeReport(Path localCsvFile, String objectKey) {
        String normalizedPrefix = (prefix == null || prefix.isBlank()) ? "" : prefix.replaceAll("/+$", "") + "/";
        String key = normalizedPrefix + objectKey;

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType("text/csv")
                .build();

        s3Client.putObject(request, RequestBody.fromFile(localCsvFile));
        String s3Uri = "s3://" + bucket + "/" + key;
        log.info("Uploaded loyalty report to {}", s3Uri);
        return s3Uri;
    }
}
