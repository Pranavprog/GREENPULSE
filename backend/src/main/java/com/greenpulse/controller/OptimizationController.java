package com.greenpulse.controller;

import com.greenpulse.model.OptimizationAction;
import com.greenpulse.model.OptimizationRecommendation;
import com.greenpulse.service.OptimizationEngineService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/optimizations")
public class OptimizationController {

    private final OptimizationEngineService optimizationService;

    public OptimizationController(OptimizationEngineService optimizationService) {
        this.optimizationService = optimizationService;
    }

    public record RejectRequest(String reason) {}
    public record ExecuteRequest(boolean confirmProductionChange) {}

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> list(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(optimizationService.listRecommendations(status).stream().map(this::toMap).toList());
    }

    @PostMapping("/scan")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','SUSTAINABILITY_ANALYST')")
    public ResponseEntity<Map<String, Object>> runScan(Authentication auth) {
        List<OptimizationRecommendation> created = optimizationService.runOptimizationAnalysis(auth.getName());
        return ResponseEntity.ok(Map.of(
                "engineType", "RULE_BASED_DETERMINISTIC",
                "newRecommendationsCount", created.size(),
                "recommendations", created.stream().map(this::toMap).toList()
        ));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<Map<String, Object>> approve(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok(toMap(optimizationService.approveRecommendation(id, auth.getName())));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<Map<String, Object>> reject(@PathVariable Long id,
                                                      @RequestBody(required = false) RejectRequest req,
                                                      Authentication auth) {
        String reason = req != null ? req.reason() : null;
        return ResponseEntity.ok(toMap(optimizationService.rejectRecommendation(id, auth.getName(), reason)));
    }

    @PostMapping("/{id}/execute")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<Map<String, Object>> execute(@PathVariable Long id,
                                                       @RequestBody(required = false) ExecuteRequest req,
                                                       Authentication auth) {
        boolean confirmProd = req != null && req.confirmProductionChange();
        OptimizationAction action = optimizationService.executeApprovedRecommendation(id, auth.getName(), confirmProd);
        return ResponseEntity.ok(toActionMap(action));
    }

    @GetMapping("/actions")
    public ResponseEntity<List<Map<String, Object>>> listActions() {
        return ResponseEntity.ok(optimizationService.listActions().stream().map(this::toActionMap).toList());
    }

    private Map<String, Object> toMap(OptimizationRecommendation r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("applicationId", r.getApplication() != null ? r.getApplication().getId() : null);
        m.put("applicationName", r.getApplication() != null ? r.getApplication().getName() : "Platform-Wide");
        m.put("ruleCode", r.getRuleCode());
        m.put("category", r.getCategory());
        m.put("title", r.getTitle());
        m.put("identifiedProblem", r.getIdentifiedProblem());
        m.put("affectedResource", r.getAffectedResource());
        m.put("affectedResourceType", r.getAffectedResourceType());
        m.put("currentConfiguration", r.getCurrentConfiguration());
        m.put("recommendedConfiguration", r.getRecommendedConfiguration());
        m.put("expectedResourceImpact", r.getExpectedResourceImpact());
        m.put("estimatedEnergySavingsKwhMonthly", r.getEstimatedEnergySavingsKwhMonthly());
        m.put("estimatedCarbonSavingsGco2eMonthly", r.getEstimatedCarbonSavingsGco2eMonthly());
        m.put("riskLevel", r.getRiskLevel());
        m.put("explanation", r.getExplanation());
        m.put("approvalStatus", r.getApprovalStatus());
        m.put("reviewedBy", r.getReviewedBy());
        m.put("reviewedAt", r.getReviewedAt());
        m.put("rejectionReason", r.getRejectionReason());
        m.put("productionResource", r.isProductionResource());
        m.put("createdAt", r.getCreatedAt());
        return m;
    }

    private Map<String, Object> toActionMap(OptimizationAction a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("recommendationId", a.getRecommendation().getId());
        m.put("affectedResource", a.getRecommendation().getAffectedResource());
        m.put("actionType", a.getActionType());
        m.put("executionMode", a.getExecutionMode());
        m.put("status", a.getStatus());
        m.put("executedBy", a.getExecutedBy());
        m.put("beforeCpuPercent", a.getBeforeCpuPercent());
        m.put("afterCpuPercent", a.getAfterCpuPercent());
        m.put("beforeMemoryMb", a.getBeforeMemoryMb());
        m.put("afterMemoryMb", a.getAfterMemoryMb());
        m.put("beforeEnergyKwh", a.getBeforeEnergyKwh());
        m.put("afterEnergyKwh", a.getAfterEnergyKwh());
        m.put("beforeCarbonGco2e", a.getBeforeCarbonGco2e());
        m.put("afterCarbonGco2e", a.getAfterCarbonGco2e());
        m.put("workloadNormalizationFactor", a.getWorkloadNormalizationFactor());
        m.put("estimatedAvoidedGco2e", a.getEstimatedAvoidedGco2e());
        m.put("executionOutput", a.getExecutionOutput());
        m.put("executedAt", a.getExecutedAt());
        return m;
    }
}
