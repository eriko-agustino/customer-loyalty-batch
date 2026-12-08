package com.example.loyalty.batch;

import com.example.loyalty.entity.BatchExecutionLog;
import com.example.loyalty.repository.BatchExecutionLogRepository;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionListener;
import org.springframework.batch.core.StepExecution;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Component
public class BatchExecutionJobListener implements JobExecutionListener {

    private static final String LOG_ID_KEY = "batchExecutionLogId";
    private static final int MAX_ERROR_LENGTH = 2000;

    private final BatchExecutionLogRepository batchExecutionLogRepository;
    private final Clock clock;

    public BatchExecutionJobListener(BatchExecutionLogRepository batchExecutionLogRepository, Clock clock) {
        this.batchExecutionLogRepository = batchExecutionLogRepository;
        this.clock = clock;
    }

    @Override
    public void beforeJob(JobExecution jobExecution) {
        BatchExecutionLog log = new BatchExecutionLog(
                jobExecution.getJobInstance().getJobName(),
                LocalDateTime.now(clock),
                null,
                jobExecution.getStatus().name(),
                0L,
                null
        );
        BatchExecutionLog saved = batchExecutionLogRepository.save(log);
        jobExecution.getExecutionContext().putLong(LOG_ID_KEY, saved.getId());
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        long logId = jobExecution.getExecutionContext().getLong(LOG_ID_KEY, -1L);
        if (logId < 0) {
            return;
        }

        batchExecutionLogRepository.findById(logId).ifPresent(log -> {
            long processedCount = jobExecution.getStepExecutions().stream()
                    .mapToLong(StepExecution::getWriteCount)
                    .sum();

            String errorMessage = jobExecution.getAllFailureExceptions().stream()
                    .map(Throwable::getMessage)
                    .filter(msg -> msg != null && !msg.isBlank())
                    .collect(Collectors.joining("; "));

            if (errorMessage.length() > MAX_ERROR_LENGTH) {
                errorMessage = errorMessage.substring(0, MAX_ERROR_LENGTH);
            }

            log.setEndTime(LocalDateTime.now(clock));
            log.setStatus(jobExecution.getStatus().name());
            log.setProcessedCount(processedCount);
            log.setErrorMessage(errorMessage.isEmpty() ? null : errorMessage);
            batchExecutionLogRepository.save(log);
        });
    }
}
