package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "carbon_methodology_configs")
public class CarbonMethodologyConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String version;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "cpu_idle_watts_per_vcpu", nullable = false)
    private double cpuIdleWattsPerVcpu;

    @Column(name = "cpu_max_watts_per_vcpu", nullable = false)
    private double cpuMaxWattsPerVcpu;

    @Column(name = "memory_watts_per_gb", nullable = false)
    private double memoryWattsPerGb;

    @Column(name = "default_pue", nullable = false)
    private double defaultPue;

    @Column(name = "include_pue", nullable = false)
    private boolean includePue = true;

    @Column(name = "default_region", nullable = false, length = 40)
    private String defaultRegion;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "updated_by", length = 80)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public double getCpuIdleWattsPerVcpu() { return cpuIdleWattsPerVcpu; }
    public void setCpuIdleWattsPerVcpu(double cpuIdleWattsPerVcpu) { this.cpuIdleWattsPerVcpu = cpuIdleWattsPerVcpu; }
    public double getCpuMaxWattsPerVcpu() { return cpuMaxWattsPerVcpu; }
    public void setCpuMaxWattsPerVcpu(double cpuMaxWattsPerVcpu) { this.cpuMaxWattsPerVcpu = cpuMaxWattsPerVcpu; }
    public double getMemoryWattsPerGb() { return memoryWattsPerGb; }
    public void setMemoryWattsPerGb(double memoryWattsPerGb) { this.memoryWattsPerGb = memoryWattsPerGb; }
    public double getDefaultPue() { return defaultPue; }
    public void setDefaultPue(double defaultPue) { this.defaultPue = defaultPue; }
    public boolean isIncludePue() { return includePue; }
    public void setIncludePue(boolean includePue) { this.includePue = includePue; }
    public String getDefaultRegion() { return defaultRegion; }
    public void setDefaultRegion(String defaultRegion) { this.defaultRegion = defaultRegion; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
