package com.example.jobscheduler.repository;

import com.example.jobscheduler.entity.JobDefinition;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobDefinitionRepository extends JpaRepository<JobDefinition, Long> {
}
