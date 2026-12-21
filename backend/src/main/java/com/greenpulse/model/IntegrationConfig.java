package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "integration_configs")
public class IntegrationConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "integration_key", nullable = false, unique = true, length = 40)
    private String integrationKey;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "endpoint_url")
    private String endpointUrl;

    @Column(length = 100)
    private String username;

    @Column(name = "secret_configured", nullable = false)
    private boolean secretConfigured;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "connection_status", nullable = false, length = 30)
    private String connectionStatus = "NOT_CONFIGURED";

    @Column(nullable = false, length = 30)
    private String mode = "LOCAL_DEV_MODE";

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void onUpdate() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getIntegrationKey() { return integrationKey; }
    public void setIntegrationKey(String integrationKey) { this.integrationKey = integrationKey; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getEndpointUrl() { return endpointUrl; }
    public void setEndpointUrl(String endpointUrl) { this.endpointUrl = endpointUrl; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public boolean isSecretConfigured() { return secretConfigured; }
    public void setSecretConfigured(boolean secretConfigured) { this.secretConfigured = secretConfigured; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getConnectionStatus() { return connectionStatus; }
    public void setConnectionStatus(String connectionStatus) { this.connectionStatus = connectionStatus; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public Instant getLastCheckedAt() { return lastCheckedAt; }
    public void setLastCheckedAt(Instant lastCheckedAt) { this.lastCheckedAt = lastCheckedAt; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
