package com.greenpulse.controller;

import com.greenpulse.service.ReleaseComparisonService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/comparison")
public class ComparisonController {

    private final ReleaseComparisonService comparisonService;

    public ComparisonController(ReleaseComparisonService comparisonService) {
        this.comparisonService = comparisonService;
    }

    public record CreateReleaseRequest(
            Long applicationId,
            String versionTag,
            String commitHash,
            double avgCpuPercent,
            double avgMemoryMb,
            double avgResponseTimeMs,
            double p95ResponseTimeMs,
            double errorRatePercent,
            double availabilityPercent,
            long buildDurationSeconds,
            double requestsPerSecond
    ) {}

    @GetMapping("/releases")
    public ResponseEntity<List<Map<String, Object>>> listReleases(@RequestParam(required = false) Long applicationId) {
        return ResponseEntity.ok(comparisonService.listReleases(applicationId));
    }

    @PostMapping("/releases")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','DEVELOPER')")
    public ResponseEntity<Map<String, Object>> createRelease(@RequestBody CreateReleaseRequest req) {
        return ResponseEntity.ok(comparisonService.recordRelease(
                req.applicationId(), req.versionTag(), req.commitHash(),
                req.avgCpuPercent(), req.avgMemoryMb(), req.avgResponseTimeMs(),
                req.p95ResponseTimeMs(), req.errorRatePercent(), req.availabilityPercent(),
                req.buildDurationSeconds(), req.requestsPerSecond()
        ));
    }

    @GetMapping("/compare")
    public ResponseEntity<Map<String, Object>> compare(@RequestParam Long baselineId, @RequestParam Long candidateId) {
        return ResponseEntity.ok(comparisonService.compareReleases(baselineId, candidateId));
    }
}
