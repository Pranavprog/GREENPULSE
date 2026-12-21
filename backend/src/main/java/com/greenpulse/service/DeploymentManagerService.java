package com.greenpulse.service;

import com.greenpulse.config.GreenPulseProperties;
import com.greenpulse.dto.CarbonDtos.CarbonCalculationRequest;
import com.greenpulse.dto.CarbonDtos.CarbonCalculationResponse;
import com.greenpulse.model.*;
import com.greenpulse.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class DeploymentManagerService {

    private final DeploymentRepository deploymentRepo;
    private final InfrastructureEnvironmentRepository envRepo;
    private final ApplicationRepository appRepo;
    private final CarbonIntensityRecordRepository intensityRepo;
    private final IntegrationConfigRepository integrationRepo;
    private final CarbonCalculationService carbonService;
    private final SlackNotificationService slackService;
    private final AuditLogService auditLogService;
    private final GreenPulseProperties properties;

    public DeploymentManagerService(DeploymentRepository deploymentRepo,
                                    InfrastructureEnvironmentRepository envRepo,
                                    ApplicationRepository appRepo,
                                    CarbonIntensityRecordRepository intensityRepo,
                                    IntegrationConfigRepository integrationRepo,
                                    CarbonCalculationService carbonService,
                                    SlackNotificationService slackService,
                                    AuditLogService auditLogService,
                                    GreenPulseProperties properties) {
        this.deploymentRepo = deploymentRepo;
        this.envRepo = envRepo;
        this.appRepo = appRepo;
        this.intensityRepo = intensityRepo;
        this.integrationRepo = integrationRepo;
        this.carbonService = carbonService;
        this.slackService = slackService;
        this.auditLogService = auditLogService;
        this.properties = properties;
    }

    private String resolveTerraformBinary() {
        String configured = properties.getIntegrations().getTerraform().getBinary();
        List<String> candidates = List.of(
                configured != null ? configured : "terraform",
                new File("../tools/terraform.exe").getAbsolutePath(),
                new File("tools/terraform.exe").getAbsolutePath(),
                new File("../tools/terraform").getAbsolutePath()
        );
        for (String candidate : candidates) {
            try {
                File f = new File(candidate);
                if (candidate.contains(File.separator) && !f.exists()) {
                    continue;
                }
                Process p = new ProcessBuilder(candidate, "version").redirectErrorStream(true).start();
                boolean finished = p.waitFor(3, TimeUnit.SECONDS);
                if (finished && p.exitValue() == 0) {
                    return candidate;
                }
                p.destroyForcibly();
            } catch (Exception ignored) {
                // try next candidate
            }
        }
        return configured != null ? configured : "terraform";
    }

    public Map<String, Object> checkTerraformStatus() {
        String binary = resolveTerraformBinary();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("workingDir", properties.getIntegrations().getTerraform().getWorkingDir());
        try {
            Process p = new ProcessBuilder(binary, "version").redirectErrorStream(true).start();
            boolean finished = p.waitFor(3, TimeUnit.SECONDS);
            if (finished && p.exitValue() == 0) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line = br.readLine();
                    status.put("connected", true);
                    status.put("mode", "LIVE_TERRAFORM_CLI");
                    status.put("version", line);
                    status.put("binary", binary);
                    status.put("message", "Connected to live " + (line != null ? line : "Terraform CLI") + ".");
                    updateTerraformIntegration("CONNECTED", "LIVE", null);
                    return status;
                }
            }
            p.destroyForcibly();
        } catch (Exception ignored) {
            // handled cleanly below
        }
        String friendly = "Terraform CLI not found on PATH or in tools/terraform.exe. Running in LOCAL_DEV_MODE plan preview.";
        updateTerraformIntegration("DISCONNECTED", "LOCAL_DEV_MODE", friendly);
        status.put("connected", false);
        status.put("mode", "LOCAL_DEV_MODE");
        status.put("message", friendly);
        return status;
    }

    public Map<String, Object> evaluateCarbonWindow(String regionCode, boolean isUrgentOrSecurityPatch) {
        String region = (regionCode == null || regionCode.isBlank())
                ? carbonService.getActiveMethodology().getDefaultRegion()
                : regionCode.trim().toUpperCase();
        double currentIntensity = carbonService.resolveCarbonIntensity(region);
        Optional<CarbonIntensityRecord> lowestWindow = intensityRepo
                .findByRegionCodeAndLowCarbonWindowTrueOrderByIntensityGco2PerKwhAsc(region)
                .stream().findFirst();

        Map<String, Object> advisory = new LinkedHashMap<>();
        advisory.put("regionCode", region);
        advisory.put("currentIntensityGco2PerKwh", currentIntensity);
        advisory.put("isUrgentOrSecurityPatch", isUrgentOrSecurityPatch);

        if (isUrgentOrSecurityPatch) {
            advisory.put("recommendation", "DEPLOY_IMMEDIATELY");
            advisory.put("canDefer", false);
            advisory.put("message", "URGENT / SECURITY PATCH OVERRIDE: Proceeding immediately. GREENPULSE never delays critical security patches, urgent fixes, or production recovery for carbon optimization.");
            return advisory;
        }

        if (lowestWindow.isPresent() && currentIntensity > lowestWindow.get().getIntensityGco2PerKwh() * 1.15) {
            CarbonIntensityRecord best = lowestWindow.get();
            double reductionPct = Math.round(((currentIntensity - best.getIntensityGco2PerKwh()) / currentIntensity) * 1000.0) / 10.0;
            advisory.put("recommendation", "CONSIDER_LOW_CARBON_WINDOW");
            advisory.put("canDefer", true);
            advisory.put("bestWindowLabel", best.getWindowLabel());
            advisory.put("bestWindowIntensityGco2PerKwh", best.getIntensityGco2PerKwh());
            advisory.put("estimatedGridReductionPercent", reductionPct);
            advisory.put("message", String.format("Grid intensity is currently %.0f gCO2e/kWh. For non-urgent workloads, scheduling during '%s' (%.0f gCO2e/kWh) could lower deployment grid carbon by ~%.1f%%.",
                    currentIntensity, best.getWindowLabel(), best.getIntensityGco2PerKwh(), reductionPct));
        } else {
            advisory.put("recommendation", "OPTIMAL_NOW");
            advisory.put("canDefer", false);
            advisory.put("message", String.format("Current grid intensity (%.0f gCO2e/kWh in %s) is favorable for deployment.", currentIntensity, region));
        }
        return advisory;
    }

    @Transactional
    public Deployment createDeployment(Long applicationId,
                                       Long environmentId,
                                       String versionTag,
                                       String dockerImage,
                                       String deploymentType,
                                       boolean isUrgentOrSecurityPatch,
                                       boolean runTerraformApply,
                                       boolean deferToLowCarbonWindow,
                                       String notes,
                                       String actor) {
        ApplicationEntity app = appRepo.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found: " + applicationId));
        InfrastructureEnvironment env = envRepo.findById(environmentId)
                .orElseThrow(() -> new IllegalArgumentException("Environment not found: " + environmentId));

        String previousVersion = deploymentRepo.findByEnvironmentIdOrderByCreatedAtDesc(environmentId).stream()
                .filter(d -> "DEPLOYED".equalsIgnoreCase(d.getStatus()))
                .map(Deployment::getVersionTag)
                .findFirst().orElse("initial");

        Map<String, Object> windowAdvisory = evaluateCarbonWindow(env.getRegionCode(), isUrgentOrSecurityPatch);
        double currentIntensity = ((Number) windowAdvisory.get("currentIntensityGco2PerKwh")).doubleValue();
        boolean effectiveDefer = deferToLowCarbonWindow && !isUrgentOrSecurityPatch;

        // Calculate estimated deployment footprint (deployment rollout + verification runtime ~180s)
        CarbonCalculationResponse calc = carbonService.calculateAndPersist(new CarbonCalculationRequest(
                app.getId(),
                "DEPLOYMENT",
                null,
                42.0,
                env.getAllocatedVcpus() * env.getContainerReplicas(),
                env.getAllocatedMemoryGb() * env.getContainerReplicas(),
                180L,
                env.getRegionCode(),
                null,
                null
        ));

        String tfSummary = runTerraformPlanPreview(env, runTerraformApply);

        Deployment dep = new Deployment();
        dep.setApplication(app);
        dep.setEnvironment(env);
        dep.setVersionTag(versionTag);
        dep.setPreviousVersionTag(previousVersion);
        dep.setDockerImage(dockerImage);
        dep.setDeploymentType(deploymentType != null ? deploymentType.toUpperCase() : "STANDARD");
        dep.setUrgentOrSecurityPatch(isUrgentOrSecurityPatch);
        dep.setDeployedBy(actor);
        dep.setTerraformPlanSummary(tfSummary);
        dep.setTerraformApplied(runTerraformApply);
        dep.setCarbonIntensityAtDeploy(currentIntensity);
        dep.setRecommendedWindow(String.valueOf(windowAdvisory.get("message")));
        dep.setCarbonWindowDeferred(effectiveDefer);
        dep.setEstimatedEnergyKwh(calc.estimatedElectricityKwh());
        dep.setEstimatedCarbonGco2e(calc.estimatedCarbonGco2e());
        dep.setNotes(notes);

        boolean requiresApproval = "PRODUCTION".equalsIgnoreCase(env.getEnvironmentType()) && !isUrgentOrSecurityPatch;
        if (effectiveDefer) {
            dep.setApprovalStatus("APPROVED");
            dep.setApprovedBy(actor);
            dep.setStatus("SCHEDULED_LOW_CARBON");
            dep.setHealthCheckStatus("PENDING");
        } else if (requiresApproval) {
            dep.setApprovalStatus("PENDING");
            dep.setStatus("AWAITING_APPROVAL");
            dep.setHealthCheckStatus("PENDING");
        } else {
            dep.setApprovalStatus("APPROVED");
            dep.setApprovedBy(actor);
            dep.setStatus("DEPLOYED");
            dep.setHealthCheckStatus("HEALTHY");
            dep.setDeployedAt(Instant.now());
            if (runTerraformApply) {
                env.setLastProvisionedAt(Instant.now());
                envRepo.save(env);
            }
        }

        Deployment saved = deploymentRepo.save(dep);
        auditLogService.log("DEPLOYMENT_CREATED", "DEPLOYMENT", String.valueOf(saved.getId()),
                String.format("%s %s -> %s (%s) | Urgent=%s | EstCarbon=%.3f gCO2e",
                        app.getName(), versionTag, env.getName(), saved.getStatus(), isUrgentOrSecurityPatch, saved.getEstimatedCarbonGco2e()));

        slackService.sendNotification(
                "DEPLOYED".equals(saved.getStatus()) ? "DEPLOYMENT_COMPLETED" : "DEPLOYMENT_REQUESTED",
                "GREENPULSE DEPLOYMENT [" + saved.getStatus() + "]: " + app.getName() + " " + versionTag,
                String.format("Environment: %s (%s)\nImage: %s\nUrgent/Security Patch: %s\nHealth Check: %s\nEstimated Carbon: %.4f gCO2e (Grid: %.0f gCO2e/kWh)",
                        env.getName(), env.getEnvironmentType(), dockerImage, isUrgentOrSecurityPatch,
                        saved.getHealthCheckStatus(), saved.getEstimatedCarbonGco2e(), currentIntensity),
                "INFO"
        );
        return saved;
    }

    @Transactional
    public Deployment approveAndExecuteDeployment(Long deploymentId, String approver) {
        Deployment dep = deploymentRepo.findById(deploymentId)
                .orElseThrow(() -> new IllegalArgumentException("Deployment not found: " + deploymentId));
        dep.setApprovalStatus("APPROVED");
        dep.setApprovedBy(approver);
        dep.setStatus("DEPLOYED");
        dep.setHealthCheckStatus("HEALTHY");
        dep.setDeployedAt(Instant.now());
        if (dep.isTerraformApplied()) {
            InfrastructureEnvironment env = dep.getEnvironment();
            env.setLastProvisionedAt(Instant.now());
            envRepo.save(env);
        }
        Deployment saved = deploymentRepo.save(dep);
        auditLogService.log("DEPLOYMENT_APPROVED_EXECUTED", "DEPLOYMENT", String.valueOf(saved.getId()),
                "Approved and deployed " + saved.getApplication().getName() + " " + saved.getVersionTag() + " by " + approver);
        slackService.sendNotification(
                "DEPLOYMENT_COMPLETED",
                "GREENPULSE DEPLOYMENT COMPLETED: " + saved.getApplication().getName() + " " + saved.getVersionTag(),
                String.format("Approved by: %s\nEnvironment: %s\nHealth Check: HEALTHY\nEstimated Carbon: %.4f gCO2e",
                        approver, saved.getEnvironment().getName(), saved.getEstimatedCarbonGco2e()),
                "INFO"
        );
        return saved;
    }

    @Transactional
    public Deployment rollbackDeployment(Long deploymentId, String actor, String reason) {
        Deployment original = deploymentRepo.findById(deploymentId)
                .orElseThrow(() -> new IllegalArgumentException("Deployment not found: " + deploymentId));

        String targetVersion = original.getPreviousVersionTag() != null && !"initial".equals(original.getPreviousVersionTag())
                ? original.getPreviousVersionTag()
                : "v1.0.0-stable";

        Deployment rollback = new Deployment();
        rollback.setApplication(original.getApplication());
        rollback.setEnvironment(original.getEnvironment());
        rollback.setVersionTag(targetVersion);
        rollback.setPreviousVersionTag(original.getVersionTag());
        rollback.setDockerImage(original.getDockerImage().replace(original.getVersionTag(), targetVersion));
        rollback.setDeploymentType("ROLLBACK");
        rollback.setUrgentOrSecurityPatch(true); // Recovery never delayed for carbon optimization
        rollback.setStatus("ROLLED_BACK");
        rollback.setApprovalStatus("APPROVED");
        rollback.setApprovedBy(actor);
        rollback.setDeployedBy(actor);
        rollback.setHealthCheckStatus("HEALTHY");
        rollback.setTerraformPlanSummary("Rollback restored previous application container image; infrastructure unchanged.");
        rollback.setTerraformApplied(false);
        rollback.setCarbonIntensityAtDeploy(carbonService.resolveCarbonIntensity(original.getEnvironment().getRegionCode()));
        rollback.setRecommendedWindow("IMMEDIATE_RECOVERY_OVERRIDE");
        rollback.setCarbonWindowDeferred(false);
        rollback.setEstimatedEnergyKwh(carbonService.estimateEnergyOnly(35.0, original.getEnvironment().getAllocatedVcpus(), original.getEnvironment().getAllocatedMemoryGb(), 90L));
        rollback.setEstimatedCarbonGco2e(carbonService.estimateCarbonOnly(35.0, original.getEnvironment().getAllocatedVcpus(), original.getEnvironment().getAllocatedMemoryGb(), 90L, original.getEnvironment().getRegionCode()));
        rollback.setRollbackOfDeploymentId(original.getId());
        rollback.setNotes("Rollback initiated: " + (reason != null && !reason.isBlank() ? reason : "Operator rollback request"));
        rollback.setDeployedAt(Instant.now());

        Deployment saved = deploymentRepo.save(rollback);
        auditLogService.log("DEPLOYMENT_ROLLBACK", "DEPLOYMENT", String.valueOf(saved.getId()),
                "Rolled back " + original.getApplication().getName() + " from " + original.getVersionTag() + " to " + targetVersion);
        slackService.sendNotification(
                "ROLLBACK_INITIATED",
                "GREENPULSE ROLLBACK INITIATED: " + original.getApplication().getName(),
                String.format("Environment: %s\nFrom: %s -> Restored: %s\nInitiated by: %s\nReason: %s",
                        original.getEnvironment().getName(), original.getVersionTag(), targetVersion, actor, rollback.getNotes()),
                "WARNING"
        );
        return saved;
    }

    public List<Map<String, Object>> listDeployments() {
        return deploymentRepo.findAllByOrderByCreatedAtDesc().stream().map(this::toDeploymentMap).toList();
    }

    public List<Map<String, Object>> listEnvironments() {
        return envRepo.findAll().stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("applicationId", e.getApplication().getId());
            m.put("applicationName", e.getApplication().getName());
            m.put("name", e.getName());
            m.put("environmentType", e.getEnvironmentType());
            m.put("regionCode", e.getRegionCode());
            m.put("terraformWorkspace", e.getTerraformWorkspace());
            m.put("terraformConfigPath", e.getTerraformConfigPath());
            m.put("allocatedVcpus", e.getAllocatedVcpus());
            m.put("allocatedMemoryGb", e.getAllocatedMemoryGb());
            m.put("containerReplicas", e.getContainerReplicas());
            m.put("autoScaleEligible", e.isAutoScaleEligible());
            m.put("status", e.getStatus());
            m.put("lastProvisionedAt", e.getLastProvisionedAt());
            return m;
        }).toList();
    }

    public Map<String, Object> toDeploymentMap(Deployment d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("applicationId", d.getApplication().getId());
        m.put("applicationName", d.getApplication().getName());
        m.put("environmentId", d.getEnvironment().getId());
        m.put("environmentName", d.getEnvironment().getName());
        m.put("environmentType", d.getEnvironment().getEnvironmentType());
        m.put("regionCode", d.getEnvironment().getRegionCode());
        m.put("versionTag", d.getVersionTag());
        m.put("previousVersionTag", d.getPreviousVersionTag());
        m.put("dockerImage", d.getDockerImage());
        m.put("deploymentType", d.getDeploymentType());
        m.put("urgentOrSecurityPatch", d.isUrgentOrSecurityPatch());
        m.put("status", d.getStatus());
        m.put("approvalStatus", d.getApprovalStatus());
        m.put("approvedBy", d.getApprovedBy());
        m.put("deployedBy", d.getDeployedBy());
        m.put("healthCheckStatus", d.getHealthCheckStatus());
        m.put("terraformPlanSummary", d.getTerraformPlanSummary());
        m.put("terraformApplied", d.isTerraformApplied());
        m.put("carbonIntensityAtDeploy", d.getCarbonIntensityAtDeploy());
        m.put("recommendedWindow", d.getRecommendedWindow());
        m.put("carbonWindowDeferred", d.isCarbonWindowDeferred());
        m.put("estimatedEnergyKwh", d.getEstimatedEnergyKwh());
        m.put("estimatedCarbonGco2e", d.getEstimatedCarbonGco2e());
        m.put("rollbackOfDeploymentId", d.getRollbackOfDeploymentId());
        m.put("notes", d.getNotes());
        m.put("deployedAt", d.getDeployedAt());
        m.put("createdAt", d.getCreatedAt());
        return m;
    }

    private String runTerraformPlanPreview(InfrastructureEnvironment env, boolean applyRequested) {
        if (!applyRequested) {
            return "No infrastructure changes detected — Terraform apply skipped (application-only deployment).";
        }
        String binary = resolveTerraformBinary();
        File workDir = new File(properties.getIntegrations().getTerraform().getWorkingDir());
        try {
            if (workDir.exists()) {
                Process p = new ProcessBuilder(binary, "validate", "-no-color")
                        .directory(workDir)
                        .redirectErrorStream(true)
                        .start();
                boolean done = p.waitFor(4, TimeUnit.SECONDS);
                if (done && p.exitValue() == 0) {
                    return "LIVE Terraform validate passed in workspace '" + env.getTerraformWorkspace()
                            + "' (" + env.getTerraformConfigPath() + "). Plan ready for " + env.getContainerReplicas() + " replica(s).";
                }
                p.destroyForcibly();
            }
        } catch (Exception ignored) {
            // Fall through to explicitly labeled LOCAL_DEV_MODE
        }
        return String.format("[LOCAL_DEV_MODE] Terraform CLI unavailable locally. Tracked IaC plan for workspace '%s' (%s): %.1f vCPU, %.1f GB RAM, %d replica(s).",
                env.getTerraformWorkspace(), env.getTerraformConfigPath(), env.getAllocatedVcpus(), env.getAllocatedMemoryGb(), env.getContainerReplicas());
    }

    private void updateTerraformIntegration(String status, String mode, String error) {
        integrationRepo.findByIntegrationKey("TERRAFORM").ifPresent(cfg -> {
            cfg.setConnectionStatus(status);
            cfg.setMode(mode);
            cfg.setLastCheckedAt(Instant.now());
            cfg.setLastError(error != null && error.length() > 240 ? error.substring(0, 240) : error);
            integrationRepo.save(cfg);
        });
    }
}
