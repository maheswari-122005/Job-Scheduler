package com.example.jobscheduler.repository;

import com.example.jobscheduler.entity.JobSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface JobScheduleRepository extends JpaRepository<JobSchedule, Long> {
    List<JobSchedule> findByEnabledTrue();
}
