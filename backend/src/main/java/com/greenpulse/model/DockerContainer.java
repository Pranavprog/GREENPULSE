package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "docker_containers")
public class DockerContainer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "application_id")
    private ApplicationEntity application;

    @Column(name = "container_id", nullable = false, unique = true, length = 100)
    private String containerId;

    @Column(name = "container_name", nullable = false, length = 140)
    private String containerName;

    @Column(nullable = false, length = 200)
    private String image;

    @Column(name = "environment_type", nullable = false, length = 30)
    private String environmentType = "DEVELOPMENT";

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "data_source", nullable = false, length = 30)
    private String dataSource = "LOCAL_DEV_MODE";

    @Column(name = "cpu_usage_percent", nullable = false)
    private double cpuUsagePercent;

    @Column(name = "allocated_vcpus", nullable = false)
    private double allocatedVcpus = 1.0;

    @Column(name = "memory_usage_mb", nullable = false)
    private double memoryUsageMb;

    @Column(name = "memory_limit_mb", nullable = false)
    private double memoryLimitMb = 512.0;

    @Column(name = "network_rx_mb", nullable = false)
    private double networkRxMb;

    @Column(name = "network_tx_mb", nullable = false)
    private double networkTxMb;

    @Column(name = "block_read_mb", nullable = false)
    private double blockReadMb;

    @Column(name = "block_write_mb", nullable = false)
    private double blockWriteMb;

    @Column(name = "uptime_seconds", nullable = false)
    private long uptimeSeconds;

    @Column(name = "is_production", nullable = false)
    private boolean production;

    @Column(name = "last_synced_at", nullable = false)
    private Instant lastSyncedAt = Instant.now();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public double getMemoryUtilizationPercent() {
        if (memoryLimitMb <= 0) return 0.0;
        return (memoryUsageMb / memoryLimitMb) * 100.0;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ApplicationEntity getApplication() { return application; }
    public void setApplication(ApplicationEntity application) { this.application = application; }
    public String getContainerId() { return containerId; }
    public void setContainerId(String containerId) { this.containerId = containerId; }
    public String getContainerName() { return containerName; }
    public void setContainerName(String containerName) { this.containerName = containerName; }
    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }
    public String getEnvironmentType() { return environmentType; }
    public void setEnvironmentType(String environmentType) { this.environmentType = environmentType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public double getCpuUsagePercent() { return cpuUsagePercent; }
    public void setCpuUsagePercent(double cpuUsagePercent) { this.cpuUsagePercent = cpuUsagePercent; }
    public double getAllocatedVcpus() { return allocatedVcpus; }
    public void setAllocatedVcpus(double allocatedVcpus) { this.allocatedVcpus = allocatedVcpus; }
    public double getMemoryUsageMb() { return memoryUsageMb; }
    public void setMemoryUsageMb(double memoryUsageMb) { this.memoryUsageMb = memoryUsageMb; }
    public double getMemoryLimitMb() { return memoryLimitMb; }
    public void setMemoryLimitMb(double memoryLimitMb) { this.memoryLimitMb = memoryLimitMb; }
    public double getNetworkRxMb() { return networkRxMb; }
    public void setNetworkRxMb(double networkRxMb) { this.networkRxMb = networkRxMb; }
    public double getNetworkTxMb() { return networkTxMb; }
    public void setNetworkTxMb(double networkTxMb) { this.networkTxMb = networkTxMb; }
    public double getBlockReadMb() { return blockReadMb; }
    public void setBlockReadMb(double blockReadMb) { this.blockReadMb = blockReadMb; }
    public double getBlockWriteMb() { return blockWriteMb; }
    public void setBlockWriteMb(double blockWriteMb) { this.blockWriteMb = blockWriteMb; }
    public long getUptimeSeconds() { return uptimeSeconds; }
    public void setUptimeSeconds(long uptimeSeconds) { this.uptimeSeconds = uptimeSeconds; }
    public boolean isProduction() { return production; }
    public void setProduction(boolean production) { this.production = production; }
    public Instant getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(Instant lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
