package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "jenkins_builds")
public class JenkinsBuild {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "application_id", nullable = false)
    private ApplicationEntity application;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "repository_id")
    private RepositoryEntity repository;

    @Column(name = "job_name", nullable = false, length = 140)
    private String jobName;

    @Column(name = "build_number", nullable = false)
    private int buildNumber;

    @Column(nullable = false, length = 100)
    private String branch;

    @Column(name = "commit_hash", nullable = false, length = 64)
    private String commitHash;

    @Column(name = "triggered_by", nullable = false, length = 80)
    private String triggeredBy;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "data_source", nullable = false, length = 30)
    private String dataSource = "LOCAL_DEV_MODE";

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "duration_seconds", nullable = false)
    private long durationSeconds;

    @Column(name = "avg_cpu_percent")
    private Double avgCpuPercent;

    @Column(name = "avg_memory_mb")
    private Double avgMemoryMb;

    @Column(name = "allocated_vcpus", nullable = false)
    private double allocatedVcpus = 2.0;

    @Column(name = "allocated_memory_gb", nullable = false)
    private double allocatedMemoryGb = 4.0;

    @Column(name = "estimated_energy_kwh", nullable = false)
    private double estimatedEnergyKwh;

    @Column(name = "estimated_carbon_gco2e", nullable = false)
    private double estimatedCarbonGco2e;

    @Column(name = "cached_dependencies_used", nullable = false)
    private boolean cachedDependenciesUsed = true;

    @Column(name = "log_excerpt", columnDefinition = "TEXT")
    private String logExcerpt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "build", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stageOrder ASC")
    private List<PipelineStage> stages = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ApplicationEntity getApplication() { return application; }
    public void setApplication(ApplicationEntity application) { this.application = application; }
    public RepositoryEntity getRepository() { return repository; }
    public void setRepository(RepositoryEntity repository) { this.repository = repository; }
    public String getJobName() { return jobName; }
    public void setJobName(String jobName) { this.jobName = jobName; }
    public int getBuildNumber() { return buildNumber; }
    public void setBuildNumber(int buildNumber) { this.buildNumber = buildNumber; }
    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }
    public String getCommitHash() { return commitHash; }
    public void setCommitHash(String commitHash) { this.commitHash = commitHash; }
    public String getTriggeredBy() { return triggeredBy; }
    public void setTriggeredBy(String triggeredBy) { this.triggeredBy = triggeredBy; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public long getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(long durationSeconds) { this.durationSeconds = durationSeconds; }
    public Double getAvgCpuPercent() { return avgCpuPercent; }
    public void setAvgCpuPercent(Double avgCpuPercent) { this.avgCpuPercent = avgCpuPercent; }
    public Double getAvgMemoryMb() { return avgMemoryMb; }
    public void setAvgMemoryMb(Double avgMemoryMb) { this.avgMemoryMb = avgMemoryMb; }
    public double getAllocatedVcpus() { return allocatedVcpus; }
    public void setAllocatedVcpus(double allocatedVcpus) { this.allocatedVcpus = allocatedVcpus; }
    public double getAllocatedMemoryGb() { return allocatedMemoryGb; }
    public void setAllocatedMemoryGb(double allocatedMemoryGb) { this.allocatedMemoryGb = allocatedMemoryGb; }
    public double getEstimatedEnergyKwh() { return estimatedEnergyKwh; }
    public void setEstimatedEnergyKwh(double estimatedEnergyKwh) { this.estimatedEnergyKwh = estimatedEnergyKwh; }
    public double getEstimatedCarbonGco2e() { return estimatedCarbonGco2e; }
    public void setEstimatedCarbonGco2e(double estimatedCarbonGco2e) { this.estimatedCarbonGco2e = estimatedCarbonGco2e; }
    public boolean isCachedDependenciesUsed() { return cachedDependenciesUsed; }
    public void setCachedDependenciesUsed(boolean cachedDependenciesUsed) { this.cachedDependenciesUsed = cachedDependenciesUsed; }
    public String getLogExcerpt() { return logExcerpt; }
    public void setLogExcerpt(String logExcerpt) { this.logExcerpt = logExcerpt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public List<PipelineStage> getStages() { return stages; }
    public void setStages(List<PipelineStage> stages) { this.stages = stages; }
}
