package com.example.jobscheduler.service;

import com.example.jobscheduler.entity.JobSchedule;
import com.example.jobscheduler.repository.JobScheduleRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Service
public class SchedulerManager {

    // Dependencies
    private final TaskScheduler taskScheduler;
    private final JobScheduleRepository jobScheduleRepository;
    private final com.example.jobscheduler.repository.JobInstanceRepository jobInstanceRepository;
    private final QueueService queueService;

    // In-memory map: scheduleId -> ScheduledFuture
    private final ConcurrentHashMap<Long, ScheduledFuture<?>> scheduledTasks = new ConcurrentHashMap<>();

    public SchedulerManager(TaskScheduler taskScheduler,
            JobScheduleRepository jobScheduleRepository,
            com.example.jobscheduler.repository.JobInstanceRepository jobInstanceRepository,
            QueueService queueService) {
        this.taskScheduler = taskScheduler;
        this.jobScheduleRepository = jobScheduleRepository;
        this.jobInstanceRepository = jobInstanceRepository;
        this.queueService = queueService;
    }

    @PostConstruct
    public void init() {
        // Load all enabled schedules
        List<JobSchedule> enabledSchedules = jobScheduleRepository.findByEnabledTrue();
        for (JobSchedule schedule : enabledSchedules) {
            scheduleJob(schedule);
        }
        System.out.println("Scheduler initialized. Loaded " + enabledSchedules.size() + " schedules.");
    }

    public void scheduleJob(JobSchedule schedule) {
        // Cancel existing if any (e.g. update)
        if (scheduledTasks.containsKey(schedule.getId())) {
            cancelJob(schedule.getId());
        }

        if (!schedule.isEnabled()) {
            return;
        }

        Runnable task = () -> {
            // Trigger the job execution via Queue

            // 1. Create JobInstance (PENDING)
            com.example.jobscheduler.entity.JobInstance instance = new com.example.jobscheduler.entity.JobInstance();
            instance.setJobDefinition(schedule.getJobDefinition());
            instance.setInputPayload(null); // Scheduled jobs usually have default payload from definition or none
            instance.setStatus(com.example.jobscheduler.entity.JobInstance.Status.PENDING);
            instance.setScheduledAt(java.time.Instant.now());
            instance.setAttemptCount(0);
            instance.setMaxAttempts(3); // Default

            com.example.jobscheduler.entity.JobInstance savedInstance = jobInstanceRepository.save(instance);

            // 2. Push to Queue
            if (queueService.isIntegrated()) {
                boolean pushed = queueService.push(savedInstance.getId());
                if (!pushed) {
                    savedInstance.setStatus(com.example.jobscheduler.entity.JobInstance.Status.FAILED);
                    savedInstance.setErrorMessage("Queue push failed for scheduled job");
                    jobInstanceRepository.save(savedInstance);
                    System.err.println("Queue push failed for scheduled jobInstanceId=" + savedInstance.getId());
                }
            } else {
                System.err.println("Queue not integrated for scheduled job. Skipping execution or need fallback.");
                // For now just log, strict queue requirement.
            }

            // Update last triggered time
            schedule.setLastTriggeredAt(java.time.Instant.now());
            jobScheduleRepository.save(schedule);
        };

        ScheduledFuture<?> future;
        if (schedule.getCronExpression() != null && !schedule.getCronExpression().isEmpty()) {
            future = taskScheduler.schedule(task, new CronTrigger(schedule.getCronExpression()));
        } else if (schedule.getRunAt() != null) {
            future = taskScheduler.schedule(task, schedule.getRunAt());
        } else {
            // Invalid schedule
            System.err.println("Invalid schedule: " + schedule.getId());
            return;
        }

        scheduledTasks.put(schedule.getId(), future);
    }

    public void cancelJob(Long scheduleId) {
        ScheduledFuture<?> future = scheduledTasks.remove(scheduleId);
        if (future != null) {
            future.cancel(false); // Don't interrupt if running? Or true? Usually false is safer for transactions.
        }
    }
}
