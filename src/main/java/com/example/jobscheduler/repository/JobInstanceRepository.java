package com.example.jobscheduler.repository;

import com.example.jobscheduler.entity.JobInstance;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobInstanceRepository extends JpaRepository<JobInstance, Long> {
}
