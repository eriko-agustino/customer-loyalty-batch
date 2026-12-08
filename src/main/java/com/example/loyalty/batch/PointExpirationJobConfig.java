package com.example.loyalty.batch;

import com.example.loyalty.dto.PointExpirationItem;
import com.example.loyalty.entity.PointLot;
import com.example.loyalty.processor.PointExpirationProcessor;
import com.example.loyalty.writer.PointExpirationWriter;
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

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

@Configuration
public class PointExpirationJobConfig {

    private static final int CHUNK_SIZE = 100;

    @Bean
    @StepScope
    public JpaCursorItemReader<PointLot> pointExpirationReader(
            EntityManagerFactory entityManagerFactory,
            Clock clock
    ) {
        LocalDateTime cutoffTime = LocalDateTime.now(clock);
        return new JpaCursorItemReaderBuilder<PointLot>()
                .name("pointExpirationReader")
                .entityManagerFactory(entityManagerFactory)
                .queryString("""
                        SELECT pl FROM PointLot pl
                        JOIN FETCH pl.customer
                        WHERE pl.remainingPoints > 0
                          AND pl.expiresAt <= :cutoffTime
                        ORDER BY pl.id ASC
                        """)
                .parameterValues(Map.of("cutoffTime", cutoffTime))
                .saveState(false)
                .build();
    }

    @Bean
    public Step pointExpirationStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            JpaCursorItemReader<PointLot> pointExpirationReader,
            PointExpirationProcessor pointExpirationProcessor,
            PointExpirationWriter pointExpirationWriter
    ) {
        return new StepBuilder("pointExpirationStep", jobRepository)
                .<PointLot, PointExpirationItem>chunk(CHUNK_SIZE, transactionManager)
                .reader(pointExpirationReader)
                .processor(pointExpirationProcessor)
                .writer(pointExpirationWriter)
                .build();
    }

    @Bean
    public Job pointExpirationJob(
            JobRepository jobRepository,
            Step pointExpirationStep,
            BatchExecutionJobListener batchExecutionJobListener
    ) {
        return new JobBuilder("pointExpirationJob", jobRepository)
                .listener(batchExecutionJobListener)
                .start(pointExpirationStep)
                .build();
    }
}
