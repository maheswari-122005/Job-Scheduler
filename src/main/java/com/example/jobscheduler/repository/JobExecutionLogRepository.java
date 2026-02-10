package com.example.jobscheduler.repository;

import com.example.jobscheduler.entity.JobExecutionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface JobExecutionLogRepository extends JpaRepository<JobExecutionLog, Long> {
    List<JobExecutionLog> findByJobInstanceIdOrderByCreatedAtAsc(Long jobInstanceId);
}
