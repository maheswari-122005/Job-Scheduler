package com.example.jobscheduler;

import com.example.jobscheduler.entity.*;
import com.example.jobscheduler.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReproductionTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JobTypeRepository jobTypeRepository;

    @Autowired
    private JobDefinitionRepository jobDefinitionRepository;

    @Autowired
    private JobInstanceRepository jobInstanceRepository;

    @Autowired
    private JobExecutionLogRepository jobExecutionLogRepository;

    @Test
    void testLogsAreCreated() throws InterruptedException {
        // 1. Create JobType
        JobType jobType = new JobType();
        jobType.setCode("LOG_TEST");
        jobType.setDescription("Test Logging");
        jobType.setEnabled(true);
        jobType = jobTypeRepository.save(jobType);

        // 2. Create JobDefinition
        JobDefinition jobDef = new JobDefinition();
        jobDef.setName("Log Test Job");
        jobDef.setJobType(jobType);
        jobDef.setEnabled(true);
        jobDef = jobDefinitionRepository.save(jobDef);

        // 3. Trigger Job
        Long defId = jobDef.getId();
        Map<String, Object> request = Map.of("jobDefinitionId", defId, "payload", Map.of("foo", "bar"));

        @SuppressWarnings("unchecked")
        ResponseEntity<Map<String, Object>> response = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>) restTemplate.postForEntity("/api/jobs/trigger", request, Map.class);
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();

        // 4. Wait for execution
        Thread.sleep(3000);

        // 5. Verify Instance
        List<JobInstance> instances = jobInstanceRepository.findAll();
        JobInstance instance = instances.stream()
                .filter(i -> i.getJobDefinition().getId().equals(defId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Job Instance not found"));

        assertThat(instance.getStatus()).isIn(JobInstance.Status.SUCCESS, JobInstance.Status.FAILED);

        // 6. Verify Logs
        List<JobExecutionLog> logs = jobExecutionLogRepository.findByJobInstanceIdOrderByCreatedAtAsc(instance.getId());

        // This assertion is expected to fail if the bug exists
        assertThat(logs).isNotEmpty().withFailMessage("Logs should not be empty for executed job");
    }
}
