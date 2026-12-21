package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "optimization_actions")
public class OptimizationAction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "recommendation_id", nullable = false)
    private OptimizationRecommendation recommendation;

    @Column(name = "action_type", nullable = false, length = 60)
    private String actionType;

    @Column(name = "execution_mode", nullable = false, length = 40)
    private String executionMode;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "executed_by", nullable = false, length = 80)
    private String executedBy;

    @Column(name = "before_cpu_percent")
    private Double beforeCpuPercent;

    @Column(name = "after_cpu_percent")
    private Double afterCpuPercent;

    @Column(name = "before_memory_mb")
    private Double beforeMemoryMb;

    @Column(name = "after_memory_mb")
    private Double afterMemoryMb;

    @Column(name = "before_energy_kwh", nullable = false)
    private double beforeEnergyKwh;

    @Column(name = "after_energy_kwh", nullable = false)
    private double afterEnergyKwh;

    @Column(name = "before_carbon_gco2e", nullable = false)
    private double beforeCarbonGco2e;

    @Column(name = "after_carbon_gco2e", nullable = false)
    private double afterCarbonGco2e;

    @Column(name = "workload_normalization_factor", nullable = false)
    private double workloadNormalizationFactor = 1.0;

    @Column(name = "estimated_avoided_gco2e", nullable = false)
    private double estimatedAvoidedGco2e;

    @Column(name = "execution_output", columnDefinition = "TEXT")
    private String executionOutput;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public OptimizationRecommendation getRecommendation() { return recommendation; }
    public void setRecommendation(OptimizationRecommendation recommendation) { this.recommendation = recommendation; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getExecutionMode() { return executionMode; }
    public void setExecutionMode(String executionMode) { this.executionMode = executionMode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getExecutedBy() { return executedBy; }
    public void setExecutedBy(String executedBy) { this.executedBy = executedBy; }
    public Double getBeforeCpuPercent() { return beforeCpuPercent; }
    public void setBeforeCpuPercent(Double beforeCpuPercent) { this.beforeCpuPercent = beforeCpuPercent; }
    public Double getAfterCpuPercent() { return afterCpuPercent; }
    public void setAfterCpuPercent(Double afterCpuPercent) { this.afterCpuPercent = afterCpuPercent; }
    public Double getBeforeMemoryMb() { return beforeMemoryMb; }
    public void setBeforeMemoryMb(Double beforeMemoryMb) { this.beforeMemoryMb = beforeMemoryMb; }
    public Double getAfterMemoryMb() { return afterMemoryMb; }
    public void setAfterMemoryMb(Double afterMemoryMb) { this.afterMemoryMb = afterMemoryMb; }
    public double getBeforeEnergyKwh() { return beforeEnergyKwh; }
    public void setBeforeEnergyKwh(double beforeEnergyKwh) { this.beforeEnergyKwh = beforeEnergyKwh; }
    public double getAfterEnergyKwh() { return afterEnergyKwh; }
    public void setAfterEnergyKwh(double afterEnergyKwh) { this.afterEnergyKwh = afterEnergyKwh; }
    public double getBeforeCarbonGco2e() { return beforeCarbonGco2e; }
    public void setBeforeCarbonGco2e(double beforeCarbonGco2e) { this.beforeCarbonGco2e = beforeCarbonGco2e; }
    public double getAfterCarbonGco2e() { return afterCarbonGco2e; }
    public void setAfterCarbonGco2e(double afterCarbonGco2e) { this.afterCarbonGco2e = afterCarbonGco2e; }
    public double getWorkloadNormalizationFactor() { return workloadNormalizationFactor; }
    public void setWorkloadNormalizationFactor(double workloadNormalizationFactor) { this.workloadNormalizationFactor = workloadNormalizationFactor; }
    public double getEstimatedAvoidedGco2e() { return estimatedAvoidedGco2e; }
    public void setEstimatedAvoidedGco2e(double estimatedAvoidedGco2e) { this.estimatedAvoidedGco2e = estimatedAvoidedGco2e; }
    public String getExecutionOutput() { return executionOutput; }
    public void setExecutionOutput(String executionOutput) { this.executionOutput = executionOutput; }
    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }
}
