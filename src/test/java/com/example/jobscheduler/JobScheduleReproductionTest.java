package com.example.jobscheduler;

import com.example.jobscheduler.entity.JobDefinition;
import com.example.jobscheduler.entity.JobSchedule;
import com.example.jobscheduler.entity.JobType;
import com.example.jobscheduler.repository.JobDefinitionRepository;
import com.example.jobscheduler.repository.JobScheduleRepository;
import com.example.jobscheduler.repository.JobTypeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JobScheduleReproductionTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JobTypeRepository jobTypeRepository;

    @Autowired
    private JobDefinitionRepository jobDefinitionRepository;

    @Autowired
    private JobScheduleRepository jobScheduleRepository;

    @Test
    void testCreateAndGetJobSchedule_ShouldSucceed() {
        // Setup prerequisites
        JobType jobType = new JobType();
        jobType.setCode("TEST_TYPE_SCHED");
        jobType.setDescription("Test Type for Schedule");
        jobType.setEnabled(true);
        jobType = jobTypeRepository.save(jobType);

        JobDefinition jobDef = new JobDefinition();
        jobDef.setJobType(jobType);
        jobDef.setName("Test Job Def");
        // jobDef.setDescription("For Schedule Test"); // Field does not exist
        jobDef.setParams("{\"key\":\"val\"}"); // Replaces setConfiguration
        jobDef = jobDefinitionRepository.save(jobDef);

        // Create Schedule via API (or directly repository to test retrieval)
        // Testing via API as per user report "path=/api/job-schedules"

        // Let's try to insert one directly and then fetch it via API
        JobSchedule schedule = new JobSchedule();
        schedule.setJobDefinition(jobDef);
        schedule.setRunAt(Instant.now().plusSeconds(3600));
        schedule.setTimezone("UTC");
        schedule.setEnabled(true);
        // PrePersist sets createdAt, updatedAt

        JobSchedule saved = jobScheduleRepository.save(schedule);

        System.out.println("Saved Schedule ID: " + saved.getId());

        // Now try to fetch it
        ResponseEntity<String> response = restTemplate.getForEntity("/api/job-schedules", String.class);
        System.out.println("GET /api/job-schedules status: " + response.getStatusCode());
        System.out.println("Response Body: " + response.getBody());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
