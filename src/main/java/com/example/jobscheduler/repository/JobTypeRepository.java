package com.example.jobscheduler.repository;

import com.example.jobscheduler.entity.JobType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface JobTypeRepository extends JpaRepository<JobType, Long> {
    Optional<JobType> findByCode(String code);
}
