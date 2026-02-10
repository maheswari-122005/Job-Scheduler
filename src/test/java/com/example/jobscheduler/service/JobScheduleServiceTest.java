package com.example.jobscheduler.service;

import com.example.jobscheduler.entity.JobDefinition;
import com.example.jobscheduler.entity.JobSchedule;
import com.example.jobscheduler.repository.JobDefinitionRepository;
import com.example.jobscheduler.repository.JobScheduleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class JobScheduleServiceTest {

    @Mock
    private JobDefinitionRepository jobDefinitionRepository;

    @Mock
    private JobScheduleRepository jobScheduleRepository;

    @Mock
    private SchedulerManager schedulerManager;

    @InjectMocks
    private JobManagementService jobManagementService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void createJobSchedule_ShouldConvertRunAtToUTC_AndGenerateCron() {
        // Arrange
        Long jobDefId = 1L;
        JobDefinition jobDef = new JobDefinition();
        jobDef.setId(jobDefId);

        LocalDateTime localRunAt = LocalDateTime.of(2026, 2, 1, 9, 30, 0); // 2026-02-01T09:30:00
        String timezone = "Asia/Kolkata"; // UTC+05:30

        when(jobDefinitionRepository.findById(jobDefId)).thenReturn(Optional.of(jobDef));
        when(jobScheduleRepository.save(any(JobSchedule.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        jobManagementService.createJobSchedule(jobDefId, localRunAt, timezone, true);

        // Assert
        ArgumentCaptor<JobSchedule> captor = ArgumentCaptor.forClass(JobSchedule.class);
        verify(jobScheduleRepository).save(captor.capture());

        JobSchedule saved = captor.getValue();

        // Expected UTC time: 2026-02-01 09:30:00 - 05:30 = 04:00:00 UTC
        Instant expectedInstant = ZonedDateTime.of(localRunAt, ZoneId.of(timezone)).toInstant();
        assertEquals(expectedInstant, saved.getRunAt(), "runAt should be converted to UTC Instant");
        assertEquals("2026-02-01T04:00:00Z", saved.getRunAt().toString());

        // Expected Cron: 0 30 9 1 2 ?
        // Our simple generator does: sec min hour day month ?
        assertEquals("0 30 9 1 2 ?", saved.getCronExpression(), "Cron expression should be generated from local time");
        assertEquals(timezone, saved.getTimezone());
    }

    @Test
    void createJobSchedule_UserExample_ShouldConvertCorrectly() {
        // User Example:
        // Input: runAt = 2026-02-01T09:30:00, timezone = Asia/Kolkata
        // Expected: runAt = 2026-02-01T04:00:00Z, cronExpression = "0 30 9 1 2 ?"

        Long jobDefId = 10L;
        JobDefinition jobDef = new JobDefinition();
        jobDef.setId(jobDefId);

        LocalDateTime runAt = LocalDateTime.parse("2026-02-01T09:30:00");
        String timezone = "Asia/Kolkata";

        when(jobDefinitionRepository.findById(jobDefId)).thenReturn(Optional.of(jobDef));
        when(jobScheduleRepository.save(any(JobSchedule.class))).thenAnswer(i -> i.getArgument(0));

        jobManagementService.createJobSchedule(jobDefId, runAt, timezone, true);

        ArgumentCaptor<JobSchedule> captor = ArgumentCaptor.forClass(JobSchedule.class);
        verify(jobScheduleRepository).save(captor.capture());
        JobSchedule saved = captor.getValue();

        assertEquals("2026-02-01T04:00:00Z", saved.getRunAt().toString());
        assertEquals("0 30 9 1 2 ?", saved.getCronExpression());
        assertEquals("Asia/Kolkata", saved.getTimezone());
    }
}
