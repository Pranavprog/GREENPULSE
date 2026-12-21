package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "carbon_estimates")
public class CarbonEstimate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "application_id")
    private ApplicationEntity application;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "energy_estimate_id", nullable = false)
    private EnergyEstimate energyEstimate;

    @Column(name = "source_type", nullable = false, length = 40)
    private String sourceType;

    @Column(name = "source_ref_id")
    private Long sourceRefId;

    @Column(name = "region_code", nullable = false, length = 40)
    private String regionCode;

    @Column(name = "carbon_intensity_gco2_per_kwh", nullable = false)
    private double carbonIntensityGco2PerKwh;

    @Column(name = "electricity_kwh", nullable = false)
    private double electricityKwh;

    @Column(name = "carbon_emissions_gco2e", nullable = false)
    private double carbonEmissionsGco2e;

    @Column(name = "methodology_version", nullable = false, length = 40)
    private String methodologyVersion;

    @Column(name = "inputs_json", nullable = false, columnDefinition = "TEXT")
    private String inputsJson;

    @Column(name = "estimated_at", nullable = false)
    private Instant estimatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ApplicationEntity getApplication() { return application; }
    public void setApplication(ApplicationEntity application) { this.application = application; }
    public EnergyEstimate getEnergyEstimate() { return energyEstimate; }
    public void setEnergyEstimate(EnergyEstimate energyEstimate) { this.energyEstimate = energyEstimate; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceRefId() { return sourceRefId; }
    public void setSourceRefId(Long sourceRefId) { this.sourceRefId = sourceRefId; }
    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }
    public double getCarbonIntensityGco2PerKwh() { return carbonIntensityGco2PerKwh; }
    public void setCarbonIntensityGco2PerKwh(double carbonIntensityGco2PerKwh) { this.carbonIntensityGco2PerKwh = carbonIntensityGco2PerKwh; }
    public double getElectricityKwh() { return electricityKwh; }
    public void setElectricityKwh(double electricityKwh) { this.electricityKwh = electricityKwh; }
    public double getCarbonEmissionsGco2e() { return carbonEmissionsGco2e; }
    public void setCarbonEmissionsGco2e(double carbonEmissionsGco2e) { this.carbonEmissionsGco2e = carbonEmissionsGco2e; }
    public String getMethodologyVersion() { return methodologyVersion; }
    public void setMethodologyVersion(String methodologyVersion) { this.methodologyVersion = methodologyVersion; }
    public String getInputsJson() { return inputsJson; }
    public void setInputsJson(String inputsJson) { this.inputsJson = inputsJson; }
    public Instant getEstimatedAt() { return estimatedAt; }
    public void setEstimatedAt(Instant estimatedAt) { this.estimatedAt = estimatedAt; }
}
