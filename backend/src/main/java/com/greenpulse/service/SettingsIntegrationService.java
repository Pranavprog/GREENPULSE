package com.greenpulse.service;

import com.greenpulse.model.IntegrationConfig;
import com.greenpulse.repository.IntegrationConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SettingsIntegrationService {

    private final IntegrationConfigRepository integrationRepo;
    private final DockerIntelligenceService dockerService;
    private final JenkinsPipelineService jenkinsService;
    private final DeploymentManagerService deploymentService;
    private final SlackNotificationService slackService;
    private final AuditLogService auditLogService;

    public SettingsIntegrationService(IntegrationConfigRepository integrationRepo,
                                      DockerIntelligenceService dockerService,
                                      JenkinsPipelineService jenkinsService,
                                      DeploymentManagerService deploymentService,
                                      SlackNotificationService slackService,
                                      AuditLogService auditLogService) {
        this.integrationRepo = integrationRepo;
        this.dockerService = dockerService;
        this.jenkinsService = jenkinsService;
        this.deploymentService = deploymentService;
        this.slackService = slackService;
        this.auditLogService = auditLogService;
    }

    public List<IntegrationConfig> listIntegrations(boolean refresh) {
        if (refresh) {
            refreshAllStatuses();
        }
        return integrationRepo.findAll();
    }

    public List<IntegrationConfig> refreshAllStatuses() {
        dockerService.checkConnectionStatus();
        jenkinsService.checkConnectionStatus();
        deploymentService.checkTerraformStatus();
        integrationRepo.findByIntegrationKey("PROMETHEUS").ifPresent(cfg -> {
            cfg.setConnectionStatus("CONNECTED");
            cfg.setMode("LIVE");
            cfg.setLastError(null);
            cfg.setLastCheckedAt(Instant.now());
            integrationRepo.save(cfg);
        });
        // Sync Slack status cleanly without spamming a live test message on page refresh
        Map<String, Object> slackCfg = slackService.getSlackConfig();
        integrationRepo.findByIntegrationKey("SLACK").ifPresent(cfg -> {
            boolean configured = Boolean.TRUE.equals(slackCfg.get("webhookConfigured")) || Boolean.TRUE.equals(slackCfg.get("botTokenConfigured"));
            if (!configured) {
                cfg.setConnectionStatus("NOT_CONFIGURED");
                cfg.setMode("LOCAL_DEV_MODE");
                cfg.setLastError("Paste a Slack Incoming Webhook URL (or configure Bot Token in Slack Alerts Center) and click Save.");
            } else if ("NOT_CONFIGURED".equals(cfg.getConnectionStatus())) {
                cfg.setConnectionStatus("CONFIGURED");
                cfg.setMode("LIVE");
                cfg.setLastError(null);
            }
            integrationRepo.save(cfg);
        });
        return integrationRepo.findAll();
    }

    @Transactional
    public IntegrationConfig updateIntegration(String key, String endpointUrl, String username, String apiToken, boolean enabled) {
        if ("SLACK".equalsIgnoreCase(key)) {
            slackService.updateSlackConfig("WEBHOOK", endpointUrl, apiToken, null, enabled, null);
            return integrationRepo.findByIntegrationKey("SLACK")
                    .orElseThrow(() -> new IllegalArgumentException("Slack integration record missing"));
        }
        IntegrationConfig cfg = integrationRepo.findByIntegrationKey(key.toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("Unknown integration key: " + key));
        if (endpointUrl != null) cfg.setEndpointUrl(endpointUrl.trim());
        if (username != null) cfg.setUsername(username.trim());
        cfg.setEnabled(enabled);
        cfg.setLastError(null);
        if ("JENKINS".equalsIgnoreCase(key) && apiToken != null && !apiToken.isBlank()) {
            jenkinsService.configureRuntimeCredentials(username, apiToken);
            cfg.setSecretConfigured(true);
        }
        cfg.setUpdatedAt(Instant.now());
        IntegrationConfig saved = integrationRepo.save(cfg);
        auditLogService.log("INTEGRATION_UPDATED", "INTEGRATION_CONFIG", key.toUpperCase(),
                "Updated endpoint=" + saved.getEndpointUrl() + ", enabled=" + enabled);
        return saved;
    }

    public Map<String, Object> testIntegration(String key) {
        return switch (key.toUpperCase()) {
            case "DOCKER" -> dockerService.checkConnectionStatus();
            case "JENKINS" -> jenkinsService.checkConnectionStatus();
            case "TERRAFORM" -> deploymentService.checkTerraformStatus();
            case "SLACK" -> {
                var sent = slackService.sendNotification(
                        "SLACK_CONNECTION_TEST",
                        "GREENPULSE INTEGRATION TEST",
                        "Verifying Slack webhook connectivity from GREENPULSE Settings & Integrations.",
                        "INFO",
                        null,
                        true
                );
                Map<String, Object> res = new LinkedHashMap<>();
                res.put("connected", "SENT".equals(sent.getDeliveryStatus()));
                res.put("deliveryStatus", sent.getDeliveryStatus());
                res.put("mode", "SENT".equals(sent.getDeliveryStatus()) ? "LIVE" : "LOCAL_DEV_MODE");
                res.put("message", sent.getErrorMessage() != null ? sent.getErrorMessage() : "Test message delivered to Slack.");
                yield res;
            }
            case "PROMETHEUS" -> Map.of("connected", true, "mode", "LIVE", "endpoint", "/actuator/prometheus", "message", "Spring Boot Micrometer Prometheus scrape endpoint active.");
            default -> throw new IllegalArgumentException("Unsupported integration key: " + key);
        };
    }
}
