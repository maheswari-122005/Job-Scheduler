package com.example.jobscheduler.controller;

import com.example.jobscheduler.entity.JobInstance;
import com.example.jobscheduler.repository.JobInstanceRepository;
import com.example.jobscheduler.service.JobExecutionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.logging.Logger;

@RestController
@RequestMapping("/api/worker")
public class JobWorkerController {

    private static final Logger logger = Logger.getLogger(JobWorkerController.class.getName());

    private final JobInstanceRepository jobInstanceRepository;
    private final JobExecutionService jobExecutionService;

    public JobWorkerController(JobInstanceRepository jobInstanceRepository, JobExecutionService jobExecutionService) {
        this.jobInstanceRepository = jobInstanceRepository;
        this.jobExecutionService = jobExecutionService;
    }

    @PostMapping("/execute")
    public ResponseEntity<Void> executeJob(@RequestBody Map<String, Object> payload) {
        logger.info("Worker received job execution request: " + payload);

        // Extract jobInstanceId
        Object idObj = payload.get("jobInstanceId");
        if (idObj == null) {
            logger.severe("Missing jobInstanceId in payload");
            return ResponseEntity.badRequest().build();
        }

        Long jobInstanceId;
        try {
            Long parsedId = null;
            if (idObj instanceof Integer) {
                parsedId = ((Integer) idObj).longValue();
            } else if (idObj instanceof Long) {
                parsedId = (Long) idObj;
            } else {
                parsedId = Long.valueOf(idObj.toString());
            }
            jobInstanceId = parsedId;
        } catch (NumberFormatException e) {
            logger.severe("Invalid jobInstanceId format: " + idObj);
            return ResponseEntity.badRequest().build();
        }

        // Fetch JobInstance
        JobInstance instance = jobInstanceRepository.findById(jobInstanceId).orElse(null);
        if (instance == null) {
            logger.severe("JobInstance not found: " + jobInstanceId);
            return ResponseEntity.notFound().build();
        }

        // Execute Job
        // Note: Payload is stored in the instance, or passed if it was transient (but
        // here we rely on DB)
        // The JobExecutionService.executeJob signature takes payload, but for retries
        // or queue consumption it might need it from instance
        // or we pass it if it's in the queue payload?
        // Current design: JobInstance has inputPayload field.

        jobExecutionService.executeJob(instance.getJobDefinition(), instance.getInputPayload(), instance);

        return ResponseEntity.ok().build();
    }
}
