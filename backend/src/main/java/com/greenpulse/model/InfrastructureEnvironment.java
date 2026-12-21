package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "infrastructure_environments")
public class InfrastructureEnvironment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "application_id", nullable = false)
    private ApplicationEntity application;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "environment_type", nullable = false, length = 30)
    private String environmentType; // DEVELOPMENT, TESTING, STAGING, PRODUCTION

    @Column(name = "region_code", nullable = false, length = 40)
    private String regionCode;

    @Column(name = "terraform_workspace", nullable = false, length = 80)
    private String terraformWorkspace;

    @Column(name = "terraform_config_path", nullable = false, length = 200)
    private String terraformConfigPath;

    @Column(name = "allocated_vcpus", nullable = false)
    private double allocatedVcpus;

    @Column(name = "allocated_memory_gb", nullable = false)
    private double allocatedMemoryGb;

    @Column(name = "container_replicas", nullable = false)
    private int containerReplicas = 1;

    @Column(name = "auto_scale_eligible", nullable = false)
    private boolean autoScaleEligible = true;

    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";

    @Column(name = "last_provisioned_at")
    private Instant lastProvisionedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ApplicationEntity getApplication() { return application; }
    public void setApplication(ApplicationEntity application) { this.application = application; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEnvironmentType() { return environmentType; }
    public void setEnvironmentType(String environmentType) { this.environmentType = environmentType; }
    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }
    public String getTerraformWorkspace() { return terraformWorkspace; }
    public void setTerraformWorkspace(String terraformWorkspace) { this.terraformWorkspace = terraformWorkspace; }
    public String getTerraformConfigPath() { return terraformConfigPath; }
    public void setTerraformConfigPath(String terraformConfigPath) { this.terraformConfigPath = terraformConfigPath; }
    public double getAllocatedVcpus() { return allocatedVcpus; }
    public void setAllocatedVcpus(double allocatedVcpus) { this.allocatedVcpus = allocatedVcpus; }
    public double getAllocatedMemoryGb() { return allocatedMemoryGb; }
    public void setAllocatedMemoryGb(double allocatedMemoryGb) { this.allocatedMemoryGb = allocatedMemoryGb; }
    public int getContainerReplicas() { return containerReplicas; }
    public void setContainerReplicas(int containerReplicas) { this.containerReplicas = containerReplicas; }
    public boolean isAutoScaleEligible() { return autoScaleEligible; }
    public void setAutoScaleEligible(boolean autoScaleEligible) { this.autoScaleEligible = autoScaleEligible; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getLastProvisionedAt() { return lastProvisionedAt; }
    public void setLastProvisionedAt(Instant lastProvisionedAt) { this.lastProvisionedAt = lastProvisionedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
