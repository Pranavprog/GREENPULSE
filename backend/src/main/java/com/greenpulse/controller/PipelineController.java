package com.greenpulse.controller;

import com.greenpulse.model.JenkinsBuild;
import com.greenpulse.service.JenkinsPipelineService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pipelines")
public class PipelineController {

    private final JenkinsPipelineService pipelineService;

    public PipelineController(JenkinsPipelineService pipelineService) {
        this.pipelineService = pipelineService;
    }

    public record RecordBuildRequest(
            Long applicationId,
            String jobName,
            Integer buildNumber,
            String branch,
            String commitHash,
            String status,
            Long durationSeconds,
            Double avgCpuPercent,
            Double avgMemoryMb,
            Double allocatedVcpus,
            Double allocatedMemoryGb,
            Boolean cachedDependenciesUsed,
            List<Map<String, Object>> stages
    ) {}

    public record SimulateBuildRequest(
            Long applicationId,
            String branch,
            String targetEnv,
            Boolean cachedDependenciesUsed,
            Boolean infraChanged,
            Integer failAtStageOrder
    ) {}

    @GetMapping("/builds")
    public ResponseEntity<List<Map<String, Object>>> listBuilds() {
        return ResponseEntity.ok(pipelineService.listBuildsWithStages());
    }

    @GetMapping("/builds/{id}")
    public ResponseEntity<Map<String, Object>> getBuild(@PathVariable Long id) {
        return ResponseEntity.ok(pipelineService.getBuildDetails(id));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> checkStatus() {
        return ResponseEntity.ok(pipelineService.checkConnectionStatus());
    }

    @PostMapping("/sync")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','DEVELOPER')")
    public ResponseEntity<Map<String, Object>> syncJenkins() {
        return ResponseEntity.ok(pipelineService.syncFromJenkins());
    }

    @PostMapping("/simulate")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','DEVELOPER')")
    public ResponseEntity<Map<String, Object>> startSimulation(@RequestBody SimulateBuildRequest req, Authentication auth) {
        return ResponseEntity.ok(pipelineService.startLiveSimulatedBuild(
                req.applicationId() != null ? req.applicationId() : 1L,
                req.branch(),
                req.targetEnv(),
                req.cachedDependenciesUsed() == null || req.cachedDependenciesUsed(),
                req.infraChanged() != null && req.infraChanged(),
                req.failAtStageOrder(),
                auth.getName()
        ));
    }

    @PostMapping("/builds/{id}/abort")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','DEVELOPER')")
    public ResponseEntity<Map<String, Object>> abortBuild(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok(pipelineService.abortBuild(id, auth.getName()));
    }

    @PostMapping("/record")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','DEVELOPER')")
    public ResponseEntity<Map<String, Object>> recordBuild(@RequestBody RecordBuildRequest req, Authentication auth) {
        JenkinsBuild saved = pipelineService.recordBuildWithStages(
                req.applicationId(),
                req.jobName(),
                req.buildNumber(),
                req.branch(),
                req.commitHash(),
                auth.getName(),
                req.status() != null ? req.status() : "SUCCESS",
                req.durationSeconds() != null ? req.durationSeconds() : 180L,
                req.avgCpuPercent() != null ? req.avgCpuPercent() : 55.0,
                req.avgMemoryMb() != null ? req.avgMemoryMb() : 1400.0,
                req.allocatedVcpus() != null ? req.allocatedVcpus() : 2.0,
                req.allocatedMemoryGb() != null ? req.allocatedMemoryGb() : 4.0,
                req.cachedDependenciesUsed() == null || req.cachedDependenciesUsed(),
                "MANUAL_TRIGGER",
                Instant.now(),
                req.stages()
        );
        return ResponseEntity.ok(pipelineService.getBuildDetails(saved.getId()));
    }

    /**
     * Endpoint invoked by Jenkinsfile Stage 13 (Carbon Metrics Collection).
     */
    @PostMapping("/webhook/jenkins")
    public ResponseEntity<Map<String, Object>> jenkinsWebhook(@RequestBody RecordBuildRequest req) {
        Long appId = req.applicationId() != null ? req.applicationId() : 1L;
        JenkinsBuild saved = pipelineService.recordBuildWithStages(
                appId,
                req.jobName(),
                req.buildNumber(),
                req.branch(),
                req.commitHash(),
                "jenkins-webhook",
                req.status() != null ? req.status() : "SUCCESS",
                req.durationSeconds() != null ? req.durationSeconds() : 180L,
                req.avgCpuPercent() != null ? req.avgCpuPercent() : 58.0,
                req.avgMemoryMb() != null ? req.avgMemoryMb() : 1500.0,
                req.allocatedVcpus() != null ? req.allocatedVcpus() : 2.0,
                req.allocatedMemoryGb() != null ? req.allocatedMemoryGb() : 4.0,
                req.cachedDependenciesUsed() == null || req.cachedDependenciesUsed(),
                "JENKINS_WEBHOOK",
                Instant.now(),
                req.stages()
        );
        return ResponseEntity.ok(pipelineService.getBuildDetails(saved.getId()));
    }
}
