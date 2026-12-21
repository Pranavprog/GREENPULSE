package com.greenpulse.controller;

import com.greenpulse.model.Deployment;
import com.greenpulse.service.DeploymentManagerService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/deployments")
public class DeploymentController {

    private final DeploymentManagerService deploymentService;

    public DeploymentController(DeploymentManagerService deploymentService) {
        this.deploymentService = deploymentService;
    }

    public record CreateDeploymentRequest(
            Long applicationId,
            Long environmentId,
            String versionTag,
            String dockerImage,
            String deploymentType,
            boolean urgentOrSecurityPatch,
            boolean runTerraformApply,
            boolean deferToLowCarbonWindow,
            String notes
    ) {}

    public record RollbackRequest(String reason) {}

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> list() {
        return ResponseEntity.ok(deploymentService.listDeployments());
    }

    @GetMapping("/environments")
    public ResponseEntity<List<Map<String, Object>>> listEnvironments() {
        return ResponseEntity.ok(deploymentService.listEnvironments());
    }

    @GetMapping("/carbon-window")
    public ResponseEntity<Map<String, Object>> evaluateWindow(@RequestParam(required = false) String regionCode,
                                                              @RequestParam(defaultValue = "false") boolean urgentOrSecurityPatch) {
        return ResponseEntity.ok(deploymentService.evaluateCarbonWindow(regionCode, urgentOrSecurityPatch));
    }

    @GetMapping("/terraform-status")
    public ResponseEntity<Map<String, Object>> terraformStatus() {
        return ResponseEntity.ok(deploymentService.checkTerraformStatus());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','DEVELOPER')")
    public ResponseEntity<Map<String, Object>> create(@RequestBody CreateDeploymentRequest req, Authentication auth) {
        Deployment dep = deploymentService.createDeployment(
                req.applicationId(), req.environmentId(), req.versionTag(), req.dockerImage(),
                req.deploymentType(), req.urgentOrSecurityPatch(), req.runTerraformApply(),
                req.deferToLowCarbonWindow(), req.notes(), auth.getName()
        );
        return ResponseEntity.ok(deploymentService.toDeploymentMap(dep));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<Map<String, Object>> approve(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok(deploymentService.toDeploymentMap(deploymentService.approveAndExecuteDeployment(id, auth.getName())));
    }

    @PostMapping("/{id}/rollback")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<Map<String, Object>> rollback(@PathVariable Long id,
                                                        @RequestBody(required = false) RollbackRequest req,
                                                        Authentication auth) {
        String reason = req != null ? req.reason() : null;
        return ResponseEntity.ok(deploymentService.toDeploymentMap(deploymentService.rollbackDeployment(id, auth.getName(), reason)));
    }
}
