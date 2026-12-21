package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "energy_estimates")
public class EnergyEstimate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "application_id")
    private ApplicationEntity application;

    @Column(name = "source_type", nullable = false, length = 40)
    private String sourceType;

    @Column(name = "source_ref_id")
    private Long sourceRefId;

    @Column(name = "methodology_version", nullable = false, length = 40)
    private String methodologyVersion;

    @Column(name = "cpu_power_watts", nullable = false)
    private double cpuPowerWatts;

    @Column(name = "memory_power_watts", nullable = false)
    private double memoryPowerWatts;

    @Column(name = "base_average_power_watts", nullable = false)
    private double baseAveragePowerWatts;

    @Column(name = "pue_factor", nullable = false)
    private double pueFactor;

    @Column(name = "pue_applied", nullable = false)
    private boolean pueApplied;

    @Column(name = "total_average_power_watts", nullable = false)
    private double totalAveragePowerWatts;

    @Column(name = "runtime_hours", nullable = false)
    private double runtimeHours;

    @Column(name = "electricity_kwh", nullable = false)
    private double electricityKwh;

    @Column(name = "assumptions_json", nullable = false, columnDefinition = "TEXT")
    private String assumptionsJson;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ApplicationEntity getApplication() { return application; }
    public void setApplication(ApplicationEntity application) { this.application = application; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceRefId() { return sourceRefId; }
    public void setSourceRefId(Long sourceRefId) { this.sourceRefId = sourceRefId; }
    public String getMethodologyVersion() { return methodologyVersion; }
    public void setMethodologyVersion(String methodologyVersion) { this.methodologyVersion = methodologyVersion; }
    public double getCpuPowerWatts() { return cpuPowerWatts; }
    public void setCpuPowerWatts(double cpuPowerWatts) { this.cpuPowerWatts = cpuPowerWatts; }
    public double getMemoryPowerWatts() { return memoryPowerWatts; }
    public void setMemoryPowerWatts(double memoryPowerWatts) { this.memoryPowerWatts = memoryPowerWatts; }
    public double getBaseAveragePowerWatts() { return baseAveragePowerWatts; }
    public void setBaseAveragePowerWatts(double baseAveragePowerWatts) { this.baseAveragePowerWatts = baseAveragePowerWatts; }
    public double getPueFactor() { return pueFactor; }
    public void setPueFactor(double pueFactor) { this.pueFactor = pueFactor; }
    public boolean isPueApplied() { return pueApplied; }
    public void setPueApplied(boolean pueApplied) { this.pueApplied = pueApplied; }
    public double getTotalAveragePowerWatts() { return totalAveragePowerWatts; }
    public void setTotalAveragePowerWatts(double totalAveragePowerWatts) { this.totalAveragePowerWatts = totalAveragePowerWatts; }
    public double getRuntimeHours() { return runtimeHours; }
    public void setRuntimeHours(double runtimeHours) { this.runtimeHours = runtimeHours; }
    public double getElectricityKwh() { return electricityKwh; }
    public void setElectricityKwh(double electricityKwh) { this.electricityKwh = electricityKwh; }
    public String getAssumptionsJson() { return assumptionsJson; }
    public void setAssumptionsJson(String assumptionsJson) { this.assumptionsJson = assumptionsJson; }
    public Instant getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(Instant calculatedAt) { this.calculatedAt = calculatedAt; }
}
