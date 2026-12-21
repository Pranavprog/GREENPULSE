package com.greenpulse;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.greenpulse.model.DockerContainer;
import com.greenpulse.model.OptimizationRecommendation;
import com.greenpulse.model.ReleaseRecord;
import com.greenpulse.repository.DockerContainerRepository;
import com.greenpulse.repository.OptimizationRecommendationRepository;
import com.greenpulse.repository.ReleaseRecordRepository;
import com.greenpulse.service.DeploymentManagerService;
import com.greenpulse.service.ReleaseComparisonService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GreenPulseIntegrationTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private DockerContainerRepository containerRepo;
    @Autowired private OptimizationRecommendationRepository recRepo;
    @Autowired private ReleaseRecordRepository releaseRepo;
    @Autowired private ReleaseComparisonService comparisonService;
    @Autowired private DeploymentManagerService deploymentService;

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    @Test
    void authAndRoleBasedAccessControlEnforced() throws Exception {
        // Invalid credentials rejected
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isBadRequest());

        // Developer can read dashboard, but cannot list all users (ADMIN only)
        String devToken = loginAndGetToken("developer", "Dev@1234");
        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + devToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.totalApplications").isNumber());

        mockMvc.perform(get("/api/auth/users").header("Authorization", "Bearer " + devToken))
                .andExpect(status().isForbidden());

        // Admin can access users and audit logs
        String adminToken = loginAndGetToken("admin", "Admin@123");
        mockMvc.perform(get("/api/auth/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/settings/audit-logs").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void applicationAndJenkinsPipelineRecordAllTenStages() throws Exception {
        String token = loginAndGetToken("devops", "Devops@123");

        // Create a new application
        MvcResult appRes = mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test-Green-API\",\"code\":\"test-green-api\",\"ownerTeam\":\"QA\",\"techStack\":\"Java 21\",\"criticality\":\"STANDARD\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long appId = objectMapper.readTree(appRes.getResponse().getContentAsString()).get("id").asLong();

        // Record Jenkins build and verify all 10 stages + carbon calculation
        MvcResult buildRes = mockMvc.perform(post("/api/pipelines/record")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "applicationId", appId,
                                "jobName", "test-green-api-ci",
                                "branch", "main",
                                "commitHash", "1234abcd",
                                "status", "SUCCESS",
                                "durationSeconds", 200,
                                "avgCpuPercent", 60.0,
                                "avgMemoryMb", 1200.0,
                                "cachedDependenciesUsed", true
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode buildJson = objectMapper.readTree(buildRes.getResponse().getContentAsString());
        assertThat(buildJson.get("stages").size()).isEqualTo(10);
        assertThat(buildJson.get("estimatedCarbonGco2e").asDouble()).isGreaterThan(0.0);
    }

    @Test
    void dockerSafeguardBlocksUnauthorizedProductionTermination() throws Exception {
        String adminToken = loginAndGetToken("admin", "Admin@123");
        DockerContainer prodContainer = containerRepo.findAll().stream()
                .filter(DockerContainer::isProduction)
                .findFirst()
                .orElseThrow();

        mockMvc.perform(post("/api/docker/containers/" + prodContainer.getId() + "/action")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"STOP\",\"explicitProductionAuthorization\":false}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("SAFEGUARD BLOCKED")));
    }

    @Test
    void optimizationWorkflowSupportsScanApprovalAndExecution() throws Exception {
        String devopsToken = loginAndGetToken("devops", "Devops@123");

        mockMvc.perform(post("/api/optimizations/scan")
                        .header("Authorization", "Bearer " + devopsToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.engineType").value("RULE_BASED_DETERMINISTIC"));

        OptimizationRecommendation pending = recRepo.findByApprovalStatusOrderByCreatedAtDesc("PENDING_APPROVAL")
                .stream()
                .filter(r -> !r.isProductionResource())
                .findFirst()
                .orElseThrow();

        mockMvc.perform(post("/api/optimizations/" + pending.getId() + "/approve")
                        .header("Authorization", "Bearer " + devopsToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("APPROVED"));

        mockMvc.perform(post("/api/optimizations/" + pending.getId() + "/execute")
                        .header("Authorization", "Bearer " + devopsToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmProductionChange\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void deploymentUrgentSecurityPatchNeverDeferredForCarbonOptimization() {
        Map<String, Object> urgent = deploymentService.evaluateCarbonWindow("IN-SOUTH", true);
        assertThat(urgent.get("recommendation")).isEqualTo("DEPLOY_IMMEDIATELY");
        assertThat(urgent.get("canDefer")).isEqualTo(false);
    }

    @Test
    void releaseComparisonGuardrailRejectsLowerCarbonWithPerformanceRegression() {
        List<ReleaseRecord> studentReleases = releaseRepo.findAllByOrderByReleasedAtDesc().stream()
                .filter(r -> "Student-Service".equals(r.getApplication().getName()))
                .toList();

        ReleaseRecord v11 = studentReleases.stream().filter(r -> "v1.1.0".equals(r.getVersionTag())).findFirst().orElseThrow();
        ReleaseRecord v12rc = studentReleases.stream().filter(r -> "v1.2.0-rc1".equals(r.getVersionTag())).findFirst().orElseThrow();

        Map<String, Object> comparison = comparisonService.compareReleases(v11.getId(), v12rc.getId());
        assertThat(comparison.get("performanceGuardrailTriggered")).isEqualTo(true);
        assertThat(comparison.get("verdict")).isEqualTo("PERFORMANCE_OR_RELIABILITY_REGRESSION");
        assertThat(comparison.get("recommendedVersion")).isEqualTo("v1.1.0");
    }

    @Test
    void csvAndPdfReportsGenerateValidArtifacts() throws Exception {
        String analystToken = loginAndGetToken("analyst", "Green@123");

        MvcResult csvRes = mockMvc.perform(get("/api/reports/csv")
                        .header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains("GREENPULSE SUSTAINABILITY REPORT");

        MvcResult pdfRes = mockMvc.perform(get("/api/reports/pdf")
                        .header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        assertThat(pdfBytes.length).isGreaterThan(1000);
        assertThat(new String(pdfBytes, 0, 4)).isEqualTo("%PDF");
    }

    @Test
    void jenkinsLiveSimulationStartsRunningAndSupportsAbort() throws Exception {
        String token = loginAndGetToken("devops", "Devops@123");

        MvcResult simRes = mockMvc.perform(post("/api/pipelines/simulate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":1,\"branch\":\"feature/green-ci\",\"targetEnv\":\"dev\",\"cachedDependenciesUsed\":true,\"infraChanged\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.dataSource").value("JENKINS_SIMULATION"))
                .andReturn();

        long buildId = objectMapper.readTree(simRes.getResponse().getContentAsString()).get("id").asLong();
        assertThat(objectMapper.readTree(simRes.getResponse().getContentAsString()).get("stages").size()).isEqualTo(10);

        mockMvc.perform(post("/api/pipelines/builds/" + buildId + "/abort")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ABORTED"));
    }

    @Test
    void slackConfigEventTogglesAndSampleAlertEndpointsWork() throws Exception {
        String adminToken = loginAndGetToken("admin", "Admin@123");

        mockMvc.perform(get("/api/slack/config").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventToggles.DOCKER_THRESHOLD_ALERT").value(true));

        mockMvc.perform(put("/api/slack/config")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryMode\":\"WEBHOOK\",\"channel\":\"#greenops-prod\",\"enabled\":true,\"eventToggles\":{\"JENKINS_BUILD_SUCCESS\":true,\"DOCKER_THRESHOLD_ALERT\":true}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.channel").value("#greenops-prod"));

        mockMvc.perform(post("/api/slack/send-sample-alert")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventType").value("DOCKER_THRESHOLD_ALERT"))
                .andExpect(jsonPath("$.channel").value("#greenops-prod"));
    }
}
