package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "release_records")
public class ReleaseRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "application_id", nullable = false)
    private ApplicationEntity application;

    @Column(name = "version_tag", nullable = false, length = 60)
    private String versionTag;

    @Column(name = "commit_hash", nullable = false, length = 64)
    private String commitHash;

    @Column(name = "avg_cpu_percent", nullable = false)
    private double avgCpuPercent;

    @Column(name = "avg_memory_mb", nullable = false)
    private double avgMemoryMb;

    @Column(name = "avg_response_time_ms", nullable = false)
    private double avgResponseTimeMs;

    @Column(name = "p95_response_time_ms", nullable = false)
    private double p95ResponseTimeMs;

    @Column(name = "error_rate_percent", nullable = false)
    private double errorRatePercent;

    @Column(name = "availability_percent", nullable = false)
    private double availabilityPercent = 99.9;

    @Column(name = "build_duration_seconds", nullable = false)
    private long buildDurationSeconds;

    @Column(name = "requests_per_second", nullable = false)
    private double requestsPerSecond = 100.0;

    @Column(name = "estimated_energy_kwh_per_1k_req", nullable = false)
    private double estimatedEnergyKwhPer1kReq;

    @Column(name = "estimated_carbon_gco2e_per_1k_req", nullable = false)
    private double estimatedCarbonGco2ePer1kReq;

    @Column(name = "build_estimated_carbon_gco2e", nullable = false)
    private double buildEstimatedCarbonGco2e;

    @Column(name = "released_at", nullable = false)
    private Instant releasedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ApplicationEntity getApplication() { return application; }
    public void setApplication(ApplicationEntity application) { this.application = application; }
    public String getVersionTag() { return versionTag; }
    public void setVersionTag(String versionTag) { this.versionTag = versionTag; }
    public String getCommitHash() { return commitHash; }
    public void setCommitHash(String commitHash) { this.commitHash = commitHash; }
    public double getAvgCpuPercent() { return avgCpuPercent; }
    public void setAvgCpuPercent(double avgCpuPercent) { this.avgCpuPercent = avgCpuPercent; }
    public double getAvgMemoryMb() { return avgMemoryMb; }
    public void setAvgMemoryMb(double avgMemoryMb) { this.avgMemoryMb = avgMemoryMb; }
    public double getAvgResponseTimeMs() { return avgResponseTimeMs; }
    public void setAvgResponseTimeMs(double avgResponseTimeMs) { this.avgResponseTimeMs = avgResponseTimeMs; }
    public double getP95ResponseTimeMs() { return p95ResponseTimeMs; }
    public void setP95ResponseTimeMs(double p95ResponseTimeMs) { this.p95ResponseTimeMs = p95ResponseTimeMs; }
    public double getErrorRatePercent() { return errorRatePercent; }
    public void setErrorRatePercent(double errorRatePercent) { this.errorRatePercent = errorRatePercent; }
    public double getAvailabilityPercent() { return availabilityPercent; }
    public void setAvailabilityPercent(double availabilityPercent) { this.availabilityPercent = availabilityPercent; }
    public long getBuildDurationSeconds() { return buildDurationSeconds; }
    public void setBuildDurationSeconds(long buildDurationSeconds) { this.buildDurationSeconds = buildDurationSeconds; }
    public double getRequestsPerSecond() { return requestsPerSecond; }
    public void setRequestsPerSecond(double requestsPerSecond) { this.requestsPerSecond = requestsPerSecond; }
    public double getEstimatedEnergyKwhPer1kReq() { return estimatedEnergyKwhPer1kReq; }
    public void setEstimatedEnergyKwhPer1kReq(double estimatedEnergyKwhPer1kReq) { this.estimatedEnergyKwhPer1kReq = estimatedEnergyKwhPer1kReq; }
    public double getEstimatedCarbonGco2ePer1kReq() { return estimatedCarbonGco2ePer1kReq; }
    public void setEstimatedCarbonGco2ePer1kReq(double estimatedCarbonGco2ePer1kReq) { this.estimatedCarbonGco2ePer1kReq = estimatedCarbonGco2ePer1kReq; }
    public double getBuildEstimatedCarbonGco2e() { return buildEstimatedCarbonGco2e; }
    public void setBuildEstimatedCarbonGco2e(double buildEstimatedCarbonGco2e) { this.buildEstimatedCarbonGco2e = buildEstimatedCarbonGco2e; }
    public Instant getReleasedAt() { return releasedAt; }
    public void setReleasedAt(Instant releasedAt) { this.releasedAt = releasedAt; }
}
