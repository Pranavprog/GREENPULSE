package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "resource_metrics")
public class ResourceMetric {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "application_id")
    private ApplicationEntity application;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "container_id")
    private DockerContainer container;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "build_id")
    private JenkinsBuild build;

    @Column(name = "metric_source", nullable = false, length = 40)
    private String metricSource;

    @Column(name = "cpu_utilization_percent", nullable = false)
    private double cpuUtilizationPercent;

    @Column(name = "memory_usage_mb", nullable = false)
    private double memoryUsageMb;

    @Column(name = "memory_limit_mb", nullable = false)
    private double memoryLimitMb;

    @Column(name = "network_io_mb", nullable = false)
    private double networkIoMb;

    @Column(name = "block_io_mb", nullable = false)
    private double blockIoMb;

    @Column(name = "runtime_seconds", nullable = false)
    private long runtimeSeconds = 60L;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ApplicationEntity getApplication() { return application; }
    public void setApplication(ApplicationEntity application) { this.application = application; }
    public DockerContainer getContainer() { return container; }
    public void setContainer(DockerContainer container) { this.container = container; }
    public JenkinsBuild getBuild() { return build; }
    public void setBuild(JenkinsBuild build) { this.build = build; }
    public String getMetricSource() { return metricSource; }
    public void setMetricSource(String metricSource) { this.metricSource = metricSource; }
    public double getCpuUtilizationPercent() { return cpuUtilizationPercent; }
    public void setCpuUtilizationPercent(double cpuUtilizationPercent) { this.cpuUtilizationPercent = cpuUtilizationPercent; }
    public double getMemoryUsageMb() { return memoryUsageMb; }
    public void setMemoryUsageMb(double memoryUsageMb) { this.memoryUsageMb = memoryUsageMb; }
    public double getMemoryLimitMb() { return memoryLimitMb; }
    public void setMemoryLimitMb(double memoryLimitMb) { this.memoryLimitMb = memoryLimitMb; }
    public double getNetworkIoMb() { return networkIoMb; }
    public void setNetworkIoMb(double networkIoMb) { this.networkIoMb = networkIoMb; }
    public double getBlockIoMb() { return blockIoMb; }
    public void setBlockIoMb(double blockIoMb) { this.blockIoMb = blockIoMb; }
    public long getRuntimeSeconds() { return runtimeSeconds; }
    public void setRuntimeSeconds(long runtimeSeconds) { this.runtimeSeconds = runtimeSeconds; }
    public Instant getMeasuredAt() { return measuredAt; }
    public void setMeasuredAt(Instant measuredAt) { this.measuredAt = measuredAt; }
}
