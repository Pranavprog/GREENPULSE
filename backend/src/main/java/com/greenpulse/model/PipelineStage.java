package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "pipeline_stages")
public class PipelineStage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "build_id", nullable = false)
    private JenkinsBuild build;

    @Column(name = "stage_order", nullable = false)
    private int stageOrder;

    @Column(name = "stage_name", nullable = false, length = 120)
    private String stageName;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "duration_seconds", nullable = false)
    private long durationSeconds;

    @Column(name = "cpu_percent")
    private Double cpuPercent;

    @Column(name = "memory_mb")
    private Double memoryMb;

    @Column(name = "estimated_energy_kwh", nullable = false)
    private double estimatedEnergyKwh;

    @Column(name = "estimated_carbon_gco2e", nullable = false)
    private double estimatedCarbonGco2e;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public JenkinsBuild getBuild() { return build; }
    public void setBuild(JenkinsBuild build) { this.build = build; }
    public int getStageOrder() { return stageOrder; }
    public void setStageOrder(int stageOrder) { this.stageOrder = stageOrder; }
    public String getStageName() { return stageName; }
    public void setStageName(String stageName) { this.stageName = stageName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public long getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(long durationSeconds) { this.durationSeconds = durationSeconds; }
    public Double getCpuPercent() { return cpuPercent; }
    public void setCpuPercent(Double cpuPercent) { this.cpuPercent = cpuPercent; }
    public Double getMemoryMb() { return memoryMb; }
    public void setMemoryMb(Double memoryMb) { this.memoryMb = memoryMb; }
    public double getEstimatedEnergyKwh() { return estimatedEnergyKwh; }
    public void setEstimatedEnergyKwh(double estimatedEnergyKwh) { this.estimatedEnergyKwh = estimatedEnergyKwh; }
    public double getEstimatedCarbonGco2e() { return estimatedCarbonGco2e; }
    public void setEstimatedCarbonGco2e(double estimatedCarbonGco2e) { this.estimatedCarbonGco2e = estimatedCarbonGco2e; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
