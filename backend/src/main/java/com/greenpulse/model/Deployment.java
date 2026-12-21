package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "deployments")
public class Deployment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "application_id", nullable = false)
    private ApplicationEntity application;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "environment_id", nullable = false)
    private InfrastructureEnvironment environment;

    @Column(name = "version_tag", nullable = false, length = 60)
    private String versionTag;

    @Column(name = "previous_version_tag", length = 60)
    private String previousVersionTag;

    @Column(name = "docker_image", nullable = false, length = 220)
    private String dockerImage;

    @Column(name = "deployment_type", nullable = false, length = 40)
    private String deploymentType = "STANDARD";

    @Column(name = "is_urgent_or_security_patch", nullable = false)
    private boolean urgentOrSecurityPatch;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "approval_status", nullable = false, length = 30)
    private String approvalStatus = "PENDING";

    @Column(name = "approved_by", length = 80)
    private String approvedBy;

    @Column(name = "deployed_by", nullable = false, length = 80)
    private String deployedBy;

    @Column(name = "health_check_status", nullable = false, length = 30)
    private String healthCheckStatus = "PENDING";

    @Column(name = "terraform_plan_summary", columnDefinition = "TEXT")
    private String terraformPlanSummary;

    @Column(name = "terraform_applied", nullable = false)
    private boolean terraformApplied;

    @Column(name = "carbon_intensity_at_deploy", nullable = false)
    private double carbonIntensityAtDeploy;

    @Column(name = "recommended_window", length = 500)
    private String recommendedWindow;

    @Column(name = "carbon_window_deferred", nullable = false)
    private boolean carbonWindowDeferred;

    @Column(name = "estimated_energy_kwh", nullable = false)
    private double estimatedEnergyKwh;

    @Column(name = "estimated_carbon_gco2e", nullable = false)
    private double estimatedCarbonGco2e;

    @Column(name = "rollback_of_deployment_id")
    private Long rollbackOfDeploymentId;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "deployed_at")
    private Instant deployedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ApplicationEntity getApplication() { return application; }
    public void setApplication(ApplicationEntity application) { this.application = application; }
    public InfrastructureEnvironment getEnvironment() { return environment; }
    public void setEnvironment(InfrastructureEnvironment environment) { this.environment = environment; }
    public String getVersionTag() { return versionTag; }
    public void setVersionTag(String versionTag) { this.versionTag = versionTag; }
    public String getPreviousVersionTag() { return previousVersionTag; }
    public void setPreviousVersionTag(String previousVersionTag) { this.previousVersionTag = previousVersionTag; }
    public String getDockerImage() { return dockerImage; }
    public void setDockerImage(String dockerImage) { this.dockerImage = dockerImage; }
    public String getDeploymentType() { return deploymentType; }
    public void setDeploymentType(String deploymentType) { this.deploymentType = deploymentType; }
    public boolean isUrgentOrSecurityPatch() { return urgentOrSecurityPatch; }
    public void setUrgentOrSecurityPatch(boolean urgentOrSecurityPatch) { this.urgentOrSecurityPatch = urgentOrSecurityPatch; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public String getDeployedBy() { return deployedBy; }
    public void setDeployedBy(String deployedBy) { this.deployedBy = deployedBy; }
    public String getHealthCheckStatus() { return healthCheckStatus; }
    public void setHealthCheckStatus(String healthCheckStatus) { this.healthCheckStatus = healthCheckStatus; }
    public String getTerraformPlanSummary() { return terraformPlanSummary; }
    public void setTerraformPlanSummary(String terraformPlanSummary) { this.terraformPlanSummary = terraformPlanSummary; }
    public boolean isTerraformApplied() { return terraformApplied; }
    public void setTerraformApplied(boolean terraformApplied) { this.terraformApplied = terraformApplied; }
    public double getCarbonIntensityAtDeploy() { return carbonIntensityAtDeploy; }
    public void setCarbonIntensityAtDeploy(double carbonIntensityAtDeploy) { this.carbonIntensityAtDeploy = carbonIntensityAtDeploy; }
    public String getRecommendedWindow() { return recommendedWindow; }
    public void setRecommendedWindow(String recommendedWindow) { this.recommendedWindow = recommendedWindow; }
    public boolean isCarbonWindowDeferred() { return carbonWindowDeferred; }
    public void setCarbonWindowDeferred(boolean carbonWindowDeferred) { this.carbonWindowDeferred = carbonWindowDeferred; }
    public double getEstimatedEnergyKwh() { return estimatedEnergyKwh; }
    public void setEstimatedEnergyKwh(double estimatedEnergyKwh) { this.estimatedEnergyKwh = estimatedEnergyKwh; }
    public double getEstimatedCarbonGco2e() { return estimatedCarbonGco2e; }
    public void setEstimatedCarbonGco2e(double estimatedCarbonGco2e) { this.estimatedCarbonGco2e = estimatedCarbonGco2e; }
    public Long getRollbackOfDeploymentId() { return rollbackOfDeploymentId; }
    public void setRollbackOfDeploymentId(Long rollbackOfDeploymentId) { this.rollbackOfDeploymentId = rollbackOfDeploymentId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getDeployedAt() { return deployedAt; }
    public void setDeployedAt(Instant deployedAt) { this.deployedAt = deployedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
