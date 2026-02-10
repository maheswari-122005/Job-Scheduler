package com.example.jobscheduler.service;

import com.example.jobscheduler.entity.JobDefinition;
import com.example.jobscheduler.entity.JobExecutionLog;
import com.example.jobscheduler.entity.JobInstance;
import com.example.jobscheduler.repository.JobExecutionLogRepository;
import com.example.jobscheduler.repository.JobInstanceRepository;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Random;

@Service
public class JobExecutionService {

    private final JobInstanceRepository jobInstanceRepository;
    private final JobExecutionLogRepository jobExecutionLogRepository;
    private final TaskScheduler taskScheduler;
    private final JobExecutionService self;

    public JobExecutionService(JobInstanceRepository jobInstanceRepository,
            JobExecutionLogRepository jobExecutionLogRepository,
            TaskScheduler taskScheduler,
            @Lazy JobExecutionService self) {
        this.jobInstanceRepository = jobInstanceRepository;
        this.jobExecutionLogRepository = jobExecutionLogRepository;
        this.taskScheduler = taskScheduler;
        this.self = self;
    }

    @Async
    public void executeJob(JobDefinition jobDefinition, String payload, JobInstance existingInstance) {
        JobInstance instance = existingInstance;
        if (instance == null) {
            instance = new JobInstance();
            instance.setJobDefinition(jobDefinition);
            instance.setInputPayload(payload);
            instance.setStatus(JobInstance.Status.RUNNING);
            instance.setAttemptCount(1);
            instance.setScheduledAt(Instant.now()); // Or actual schedule time if passed
            instance.setStartedAt(Instant.now());
            // maxAttempts should come from JobType config, defaulting to 3 for now
            instance.setMaxAttempts(3);
            instance = jobInstanceRepository.save(instance);
        } else {
            // Retry case or already queued
            instance.setStatus(JobInstance.Status.RUNNING);
            instance.setStartedAt(Instant.now());
            // attemptCount is incremented BEFORE scheduling retry or here if not
            // incremented yet
            // If we increment here, we must ensure it wasn't incremented before call
            if (existingInstance.getStatus() != JobInstance.Status.PENDING) { // First run
                // It's already 1 from creation? No, if passed existingInstance, it might be 1st
                // run from triggerJob
                // triggerJob sets attemptCount=0.
                instance.setAttemptCount(instance.getAttemptCount() + 1);
            } else {
                // It was PENDING (retry), so we increment
                instance.setAttemptCount(instance.getAttemptCount() + 1);
            }

            instance = jobInstanceRepository.save(instance);
        }

        log(instance, JobExecutionLog.LogLevel.INFO,
                "Job execution started (Attempt " + instance.getAttemptCount() + ")");

        try {
            // Simulate execution logic
            // In a real app, this would dispatch based on JobType code
            doJobLogic(jobDefinition, payload);

            instance.setStatus(JobInstance.Status.SUCCESS);
            instance.setFinishedAt(Instant.now());
            jobInstanceRepository.save(instance);
            log(instance, JobExecutionLog.LogLevel.INFO, "Job execution finished successfully");

        } catch (Throwable e) {
            log(instance, JobExecutionLog.LogLevel.ERROR, "Job execution failed: " + e.getMessage());

            // Handle retry
            if (instance.getAttemptCount() < instance.getMaxAttempts()) {
                long delay = (long) Math.pow(2, instance.getAttemptCount()) * 1000L; // Exponential backoff: 2s, 4s,
                                                                                     // 8s...
                Instant nextRun = Instant.now().plusMillis(delay);

                instance.setStatus(JobInstance.Status.PENDING);
                instance.setErrorMessage(e.getMessage());
                instance = jobInstanceRepository.save(instance);

                log(instance, JobExecutionLog.LogLevel.INFO, "Scheduling retry in " + delay + "ms");

                final JobInstance retryInstance = instance;
                taskScheduler.schedule(() -> {
                    self.executeJob(jobDefinition, payload, retryInstance);
                }, nextRun);

            } else {
                instance.setStatus(JobInstance.Status.FAILED);
                instance.setErrorMessage(e.getMessage());
                instance.setFinishedAt(Instant.now());
                jobInstanceRepository.save(instance);
                log(instance, JobExecutionLog.LogLevel.ERROR, "Max execution attempts reached. Job failed.");
            }
        }
    }

    private void doJobLogic(JobDefinition job, String payload) throws InterruptedException {
        // Mock logic
        Thread.sleep(2000);
        // 20% chance of failure for testing
        if (new Random().nextInt(10) < 2) {
            throw new RuntimeException("Random simulated failure");
        }
    }

    private void log(JobInstance instance, JobExecutionLog.LogLevel level, String message) {
        JobExecutionLog log = new JobExecutionLog();
        log.setJobInstance(instance);
        log.setLogLevel(level);
        log.setMessage(message);
        jobExecutionLogRepository.save(log);
    }
}
