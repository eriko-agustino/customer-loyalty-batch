package com.example.loyalty.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "batch_execution_log",
        indexes = {
                @Index(name = "idx_batch_log_job_name", columnList = "job_name"),
                @Index(name = "idx_batch_log_start_time", columnList = "start_time")
        }
)
public class BatchExecutionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_name", nullable = false, length = 100)
    private String jobName;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "processed_count", nullable = false)
    private long processedCount = 0L;

    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    protected BatchExecutionLog() {
    }

    public BatchExecutionLog(
            String jobName,
            LocalDateTime startTime,
            LocalDateTime endTime,
            String status,
            long processedCount,
            String errorMessage
    ) {
        this.jobName = jobName;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.processedCount = processedCount;
        this.errorMessage = errorMessage;
    }

    public Long getId() {
        return id;
    }

    public String getJobName() {
        return jobName;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public long getProcessedCount() {
        return processedCount;
    }

    public void setProcessedCount(long processedCount) {
        this.processedCount = processedCount;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
