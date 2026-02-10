package com.example.jobscheduler.controller;

import com.example.jobscheduler.entity.*;
import com.example.jobscheduler.service.JobManagementService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class JobController {

    private final JobManagementService jobManagementService;
    private final ObjectMapper objectMapper;

    public JobController(JobManagementService jobManagementService, ObjectMapper objectMapper) {
        this.jobManagementService = jobManagementService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/job-types")
    public ResponseEntity<List<JobType>> getAllJobTypes() {
        return ResponseEntity.ok(jobManagementService.getAllJobTypes());
    }

    @PostMapping("/job-types")
    public ResponseEntity<JobType> createJobType(@RequestBody @jakarta.validation.Valid JobTypeRequest request) {
        try {
            JobType jobType = new JobType();
            jobType.setCode(request.code());
            jobType.setDescription(request.description());
            jobType.setEnabled(request.enabled());

            if (request.config() != null) {
                jobType.setConfig(objectMapper.writeValueAsString(request.config()));
            }

            return new ResponseEntity<>(jobManagementService.createJobType(jobType), HttpStatus.CREATED);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid config JSON", e);
        }
    }

    @PostMapping("/job-definitions")
    public ResponseEntity<JobDefinition> createJobDefinition(@RequestBody JobDefinitionRequest request) {
        // Map request to entity
        // In real app, use ModelMapper
        JobType type = jobManagementService.getJobType(request.jobTypeId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid Job Type ID"));

        JobDefinition def = new JobDefinition();
        def.setName(request.name());
        def.setJobType(type);
        def.setParams(request.params() != null ? request.params().toString() : null);
        def.setEnabled(request.enabled());

        return new ResponseEntity<>(jobManagementService.createJobDefinition(def), HttpStatus.CREATED);
    }

    @PostMapping("/job-schedules")
    public ResponseEntity<JobSchedule> createJobSchedule(@RequestBody JobScheduleRequest request) {
        return new ResponseEntity<>(jobManagementService.createJobSchedule(
                request.jobDefinitionId(),
                request.runAt(),
                request.timezone(),
                request.enabled()), HttpStatus.CREATED);
    }

    @PostMapping("/jobs/trigger")
    public ResponseEntity<Map<String, Object>> triggerJob(@RequestBody JobTriggerRequest request) {
        if (request.jobDefinitionId() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "jobDefinitionId is required"));
        }
        JobInstance instance = jobManagementService.triggerJob(request.jobDefinitionId(), request.payload());

        return ResponseEntity.accepted().body(Map.of(
                "jobInstanceId", instance.getId(),
                "jobDefinitionId", instance.getJobDefinition().getId(),
                "status", instance.getStatus(),
                "scheduledAt", instance.getScheduledAt(),
                "createdAt", instance.getCreatedAt(),
                "message", "Job accepted and queued for asynchronous execution"));
    }

    @GetMapping("/job-instances/{id}")
    public ResponseEntity<JobInstance> getJobInstance(@PathVariable Long id) {
        return jobManagementService.getJobInstance(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/job-instances/{id}/logs")
    public ResponseEntity<List<JobExecutionLog>> getJobLogs(@PathVariable Long id) {
        return ResponseEntity.ok(jobManagementService.getJobLogs(id));
    }

    @GetMapping("/job-instances")
    public ResponseEntity<List<JobInstance>> getAllJobInstances() {
        return ResponseEntity.ok(jobManagementService.getAllJobInstances());
    }

    @GetMapping("/job-definitions")
    public ResponseEntity<List<JobDefinition>> getAllJobDefinitions() {
        return ResponseEntity.ok(jobManagementService.getAllJobDefinitions());
    }

    @GetMapping("/job-schedules")
    public ResponseEntity<List<JobSchedule>> getAllJobSchedules() {
        return ResponseEntity.ok(jobManagementService.getAllJobSchedules());
    }

    // DTOs
    public record JobTypeRequest(@jakarta.validation.constraints.NotBlank String code, String description,
            Map<String, Object> config, boolean enabled) {
    }

    public record JobDefinitionRequest(String name, Long jobTypeId, Map<String, Object> params, boolean enabled) {
    }

    public record JobScheduleRequest(Long jobDefinitionId, LocalDateTime runAt, String timezone,
            boolean enabled) {
    }

    public record JobTriggerRequest(Long jobDefinitionId, Map<String, Object> payload) {
    }
}
