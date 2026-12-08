package com.example.loyalty.batch;

import com.example.loyalty.dto.PointCalculationItem;
import com.example.loyalty.entity.PurchaseTransaction;
import com.example.loyalty.enums.PurchaseStatus;
import com.example.loyalty.processor.PointCalculationProcessor;
import com.example.loyalty.writer.PointCalculationWriter;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.database.JpaCursorItemReader;
import org.springframework.batch.item.database.builder.JpaCursorItemReaderBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.Map;

@Configuration
public class PointCalculationJobConfig {

    private static final int CHUNK_SIZE = 100;

    @Bean
    @StepScope
    public JpaCursorItemReader<PurchaseTransaction> pointCalculationReader(EntityManagerFactory entityManagerFactory) {
        return new JpaCursorItemReaderBuilder<PurchaseTransaction>()
                .name("pointCalculationReader")
                .entityManagerFactory(entityManagerFactory)
                .queryString("""
                        SELECT p FROM PurchaseTransaction p
                        JOIN FETCH p.customer
                        WHERE p.status = :status
                          AND p.pointsProcessed = false
                        ORDER BY p.id ASC
                        """)
                .parameterValues(Map.of("status", PurchaseStatus.COMPLETED))
                .saveState(false)
                .build();
    }

    @Bean
    public Step pointCalculationStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            JpaCursorItemReader<PurchaseTransaction> pointCalculationReader,
            PointCalculationProcessor pointCalculationProcessor,
            PointCalculationWriter pointCalculationWriter
    ) {
        return new StepBuilder("pointCalculationStep", jobRepository)
                .<PurchaseTransaction, PointCalculationItem>chunk(CHUNK_SIZE, transactionManager)
                .reader(pointCalculationReader)
                .processor(pointCalculationProcessor)
                .writer(pointCalculationWriter)
                .build();
    }

    @Bean
    public Job pointCalculationJob(
            JobRepository jobRepository,
            Step pointCalculationStep,
            BatchExecutionJobListener batchExecutionJobListener
    ) {
        return new JobBuilder("pointCalculationJob", jobRepository)
                .listener(batchExecutionJobListener)
                .start(pointCalculationStep)
                .build();
    }
}
