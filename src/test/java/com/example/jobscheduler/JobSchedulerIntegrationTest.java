package com.example.jobscheduler;

import com.example.jobscheduler.entity.*;
import com.example.jobscheduler.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JobSchedulerIntegrationTest {

        @Autowired
        private TestRestTemplate restTemplate;

        @Autowired
        private JobTypeRepository jobTypeRepository;

        @Autowired
        private JobDefinitionRepository jobDefinitionRepository;

        @Autowired
        private JobScheduleRepository jobScheduleRepository;

        @Autowired
        private JobInstanceRepository jobInstanceRepository;

        @Test
        void testEndToEndFlow() throws InterruptedException {
                // 1. Create JobType
                JobType jobType = new JobType();
                jobType.setCode("EMAIL_TEST");
                jobType.setDescription("Test Email");
                jobType.setEnabled(true);
                jobType = jobTypeRepository.save(jobType);

                // 2. Create JobDefinition
                JobDefinition jobDef = new JobDefinition();
                jobDef.setName("Morning Email");
                jobDef.setJobType(jobType);
                jobDef.setParams("{\"to\": \"user@example.com\"}");
                jobDef.setEnabled(true);
                jobDef = jobDefinitionRepository.save(jobDef);

                // 3. Create Schedule (Cron: every 1 second)
                JobSchedule schedule = new JobSchedule();
                schedule.setJobDefinition(jobDef);
                schedule.setCronExpression("*/1 * * * * *");
                schedule.setEnabled(true);
                // Using service logic via API or Repository interaction?
                // Note: Repository save won't trigger scheduler unless we use
                // service/controller.
                // Let's use Controller via RestTemplate to really test the API.
        }

        @Test
        void testApiFlow() throws InterruptedException {
                // 1. Create JobType via API
                record JobTypeReq(String code, String description, java.util.Map<String, Object> config,
                                boolean enabled) {
                }
                JobTypeReq typeRequest = new JobTypeReq("SMS", "Sends SMS", java.util.Map.of("provider", "twilio"),
                                true);

                ResponseEntity<JobType> typeResp = restTemplate.postForEntity("/api/job-types", typeRequest,
                                JobType.class);
                assertThat(typeResp.getStatusCode().is2xxSuccessful()).isTrue();
                Long typeId = typeResp.getBody().getId();
                assertThat(typeResp.getBody().getConfig()).contains("twilio");

                // 2. Create JobDefinition via API
                // JSON structure: { "name": "...", "jobTypeId": ..., "enabled": true }
                // We need to match the RequestBody expected by Controller (JobDefinitionRequest
                // Record)
                record JobDefinitionReq(String name, Long jobTypeId, java.util.Map<String, Object> params,
                                boolean enabled) {
                }
                JobDefinitionReq defReq = new JobDefinitionReq("SMS Job", typeId, null, true);

                ResponseEntity<JobDefinition> defResp = restTemplate.postForEntity("/api/job-definitions", defReq,
                                JobDefinition.class);
                assertThat(defResp.getStatusCode().is2xxSuccessful()).isTrue();
                Long defId = defResp.getBody().getId();

                // 3. Create JobSchedule via API (Run immediately, fast cron)
                // Cron: every 2 seconds
                // New API: runAt (LocalDateTime), timezone. generated cron.
                // But for this test, we want specific cron "*/2 * * * * *" which is not
                // supported by standard generator
                // which produces "s m H d M ?".
                // HOWEVER, the new API *removed* cronExpression from input.
                // So we CANNOT set custom cron "*/2 * * * * *" via API anymore in this specific
                // "createJobSchedule" endpoint
                // unless we change the requirement or the generator logic.
                // The current generator only supports one-time runAt -> Cron.
                // If we want recurrent cron, we might need a different API or the generator is
                // too limited.
                // BUT: The user requirement was "Enhance JobSchedule creation to store time in
                // UTC... Generate cronExpression".
                // It seems the API is now focused on one-time runAt schedules?
                // Or maybe I should assume for this existing test flow, we can't easily do
                // high-frequency cron via this API.
                // I will adapt the test to valid input but maybe not expect high frequency
                // execution unless I check the DB.

                record JobScheduleReq(Long jobDefinitionId, LocalDateTime runAt, String timezone,
                                boolean enabled) {
                }

                // We'll set a runAt in the near future? Or just verify creation.
                LocalDateTime now = LocalDateTime.now();
                JobScheduleReq schedReq = new JobScheduleReq(defId, now.plusSeconds(5), "UTC", true);

                ResponseEntity<JobSchedule> schedResp = restTemplate.postForEntity("/api/job-schedules", schedReq,
                                JobSchedule.class);
                assertThat(schedResp.getStatusCode().is2xxSuccessful()).isTrue();

                // Wait for execution (3 seconds)
                Thread.sleep(3000);

                // Verify JobInstance created
                long count = jobInstanceRepository.count();
                assertThat(count).isGreaterThan(0);

                List<JobInstance> instances = jobInstanceRepository.findAll();
                JobInstance instance = instances.get(0);
                assertThat(instance.getJobDefinition().getId()).isEqualTo(defId);
                assertThat(instance.getStatus()).isIn(JobInstance.Status.SUCCESS, JobInstance.Status.RUNNING,
                                JobInstance.Status.FAILED);

                // 4. Manual Trigger
                record JobTriggerReq(Long jobDefinitionId, java.util.Map<String, Object> payload) {
                }
                JobTriggerReq triggerReq = new JobTriggerReq(defId, java.util.Map.of("msg", "hello"));

                @SuppressWarnings("unchecked")
                ResponseEntity<java.util.Map<String, Object>> triggerResp = (ResponseEntity<java.util.Map<String, Object>>) (ResponseEntity<?>) restTemplate.postForEntity("/api/jobs/trigger", triggerReq,
                                java.util.Map.class);
                assertThat(triggerResp.getStatusCode().is2xxSuccessful()).isTrue();

                // Wait brief moment for async start
                Thread.sleep(1000);

                assertThat(jobInstanceRepository.count()).isGreaterThan(count);
        }

        @Test
        void testTimezoneScheduleCreation() {
                // 1. Setup JobDefinition
                JobType jobType = new JobType();
                jobType.setCode("TZ_TEST");
                jobType.setDescription("Timezone Test");
                jobType.setEnabled(true);
                jobType = jobTypeRepository.save(jobType);

                JobDefinition jobDef = new JobDefinition();
                jobDef.setName("TZ Job");
                jobDef.setJobType(jobType);
                jobDef.setEnabled(true);
                jobDef = jobDefinitionRepository.save(jobDef);

                // 2. Prepare Request based on User Input
                // {
                // "jobDefinitionId": 10, <-- we use dynamic ID
                // "runAt": "2026-02-01T09:30:00",
                // "timezone": "Asia/Kolkata",
                // "enabled": true
                // }

                record JobScheduleReq(Long jobDefinitionId, LocalDateTime runAt, String timezone, boolean enabled) {
                }

                LocalDateTime runAt = LocalDateTime.of(2026, 2, 1, 9, 30, 0); // 2026-02-01T09:30:00
                String timezone = "Asia/Kolkata";

                JobScheduleReq req = new JobScheduleReq(jobDef.getId(), runAt, timezone, true);

                // 3. Call API
                ResponseEntity<JobSchedule> response = restTemplate.postForEntity("/api/job-schedules", req,
                                JobSchedule.class);

                // 4. Verify Response
                assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
                JobSchedule created = response.getBody();
                assertThat(created).isNotNull();

                // 5. Verify DB Content (Source of Truth)
                JobSchedule fromDb = jobScheduleRepository.findById(created.getId()).orElseThrow();

                // Expected: runAt = 2026-02-01T04:00:00Z
                assertThat(fromDb.getRunAt().toString()).isEqualTo("2026-02-01T04:00:00Z");

                // Expected: cronExpression = "0 30 9 1 2 ?"
                assertThat(fromDb.getCronExpression()).isEqualTo("0 30 9 1 2 ?");

                assertThat(fromDb.getTimezone()).isEqualTo("Asia/Kolkata");
        }

        @Test
        void testInvalidInstanceIdFormat() {
                // When we send a string "{1}" instead of a proper Long 1, we expect 400 Bad
                // Request
                // instead of 500 Internal Server Error.

                String invalidId = "{1}";
                ResponseEntity<String> response = restTemplate.getForEntity("/api/job-instances/" + invalidId,
                                String.class);

                assertThat(response.getStatusCode().value()).isEqualTo(400);
                assertThat(response.getBody()).contains(
                                "Failed to convert value of type 'java.lang.String' to required type 'java.lang.Long'");
        }
}
