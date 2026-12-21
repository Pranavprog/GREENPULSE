package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "carbon_intensity_records")
public class CarbonIntensityRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "region_code", nullable = false, length = 40)
    private String regionCode;

    @Column(name = "region_name", nullable = false, length = 120)
    private String regionName;

    @Column(name = "intensity_gco2_per_kwh", nullable = false)
    private double intensityGco2PerKwh;

    @Column(name = "grid_source", nullable = false, length = 120)
    private String gridSource;

    @Column(name = "renewable_percent", nullable = false)
    private double renewablePercent;

    @Column(name = "window_label", length = 80)
    private String windowLabel;

    @Column(name = "is_low_carbon_window", nullable = false)
    private boolean lowCarbonWindow;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }
    public String getRegionName() { return regionName; }
    public void setRegionName(String regionName) { this.regionName = regionName; }
    public double getIntensityGco2PerKwh() { return intensityGco2PerKwh; }
    public void setIntensityGco2PerKwh(double intensityGco2PerKwh) { this.intensityGco2PerKwh = intensityGco2PerKwh; }
    public String getGridSource() { return gridSource; }
    public void setGridSource(String gridSource) { this.gridSource = gridSource; }
    public double getRenewablePercent() { return renewablePercent; }
    public void setRenewablePercent(double renewablePercent) { this.renewablePercent = renewablePercent; }
    public String getWindowLabel() { return windowLabel; }
    public void setWindowLabel(String windowLabel) { this.windowLabel = windowLabel; }
    public boolean isLowCarbonWindow() { return lowCarbonWindow; }
    public void setLowCarbonWindow(boolean lowCarbonWindow) { this.lowCarbonWindow = lowCarbonWindow; }
    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
}
