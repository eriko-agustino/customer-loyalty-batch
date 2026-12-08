package com.example.loyalty.repository;

import com.example.loyalty.entity.BatchExecutionLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BatchExecutionLogRepository extends JpaRepository<BatchExecutionLog, Long> {

    List<BatchExecutionLog> findByJobNameOrderByStartTimeDesc(String jobName);
}
