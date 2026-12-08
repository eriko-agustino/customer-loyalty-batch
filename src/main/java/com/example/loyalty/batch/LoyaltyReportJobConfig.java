package com.example.loyalty.batch;

import com.example.loyalty.report.LoyaltyReportService;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class LoyaltyReportJobConfig {

    @Bean
    public Step loyaltyReportStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            LoyaltyReportService loyaltyReportService
    ) {
        return new StepBuilder("loyaltyReportStep", jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    loyaltyReportService.generateAndExportReport();
                    contribution.incrementWriteCount(1);
                    return RepeatStatus.FINISHED;
                }, transactionManager)
                .build();
    }

    @Bean
    public Job loyaltyReportJob(
            JobRepository jobRepository,
            Step loyaltyReportStep,
            BatchExecutionJobListener batchExecutionJobListener
    ) {
        return new JobBuilder("loyaltyReportJob", jobRepository)
                .listener(batchExecutionJobListener)
                .start(loyaltyReportStep)
                .build();
    }
}
