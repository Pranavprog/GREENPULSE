package com.greenpulse.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.greenpulse.config.GreenPulseProperties;
import com.greenpulse.model.IntegrationConfig;
import com.greenpulse.model.SlackNotification;
import com.greenpulse.repository.IntegrationConfigRepository;
import com.greenpulse.repository.SlackNotificationRepository;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Full-featured Slack Notification & Alerting Service.
 *
 * Supports BOTH:
 *  1. Slack Incoming Webhook URLs (https://hooks.slack.com/services/...)
 *  2. Slack Web API Bot Tokens (xoxb-...) posting via https://slack.com/api/chat.postMessage
 *
 * Formats every notification using Slack Block Kit with severity-colored sidebars,
 * structured metadata fields, and event-level enable/disable toggles across all 10 GreenOps events.
 */
@Service
public class SlackNotificationService {

    public static final List<String> ALL_EVENT_TYPES = List.of(
            "JENKINS_BUILD_SUCCESS",
            "JENKINS_BUILD_FAILURE",
            "DOCKER_THRESHOLD_ALERT",
            "HIGH_CARBON_ESTIMATION",
            "OPTIMIZATION_GENERATED",
            "OPTIMIZATION_APPROVED",
            "DEPLOYMENT_COMPLETED",
            "DEPLOYMENT_FAILED",
            "ROLLBACK_INITIATED",
            "WEEKLY_SUSTAINABILITY_REPORT"
    );

    private static final DateTimeFormatter UTC_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);

    private final SlackNotificationRepository repository;
    private final IntegrationConfigRepository integrationConfigRepository;
    private final GreenPulseProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final AuditLogService auditLogService;

    private volatile String runtimeChannel;
    private volatile String runtimeBotToken;
    private volatile String runtimeDeliveryMode = "WEBHOOK"; // WEBHOOK or BOT_API
    private final ConcurrentHashMap<String, Boolean> eventToggles = new ConcurrentHashMap<>();

    public SlackNotificationService(SlackNotificationRepository repository,
                                    IntegrationConfigRepository integrationConfigRepository,
                                    GreenPulseProperties properties,
                                    RestClient restClient,
                                    ObjectMapper objectMapper,
                                    AuditLogService auditLogService) {
        this.repository = repository;
        this.integrationConfigRepository = integrationConfigRepository;
        this.properties = properties;
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.auditLogService = auditLogService;
        for (String ev : ALL_EVENT_TYPES) {
            eventToggles.put(ev, true);
        }
    }

    public Map<String, Object> getSlackConfig() {
        String webhook = resolveWebhookUrl();
        String botToken = resolveBotToken();
        String channel = resolveChannel();
        IntegrationConfig cfg = integrationConfigRepository.findByIntegrationKey("SLACK").orElse(null);

        boolean configured = ("BOT_API".equals(runtimeDeliveryMode) && !botToken.isBlank()) || !webhook.isBlank();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("deliveryMode", runtimeDeliveryMode);
        map.put("channel", channel);
        map.put("enabled", cfg == null || cfg.isEnabled());
        map.put("webhookConfigured", !webhook.isBlank());
        map.put("webhookMasked", maskSecret(webhook));
        map.put("botTokenConfigured", !botToken.isBlank());
        map.put("botTokenMasked", maskSecret(botToken));
        map.put("connectionStatus", cfg != null ? cfg.getConnectionStatus() : (configured ? "CONFIGURED" : "NOT_CONFIGURED"));
        map.put("mode", configured ? "LIVE" : "LOCAL_DEV_MODE");
        map.put("lastCheckedAt", cfg != null ? cfg.getLastCheckedAt() : null);
        map.put("lastError", cfg != null ? cfg.getLastError() : null);
        map.put("eventToggles", new LinkedHashMap<>(eventToggles));
        return map;
    }

    @Transactional
    public Map<String, Object> updateSlackConfig(String deliveryMode,
                                                 String webhookUrl,
                                                 String botToken,
                                                 String channel,
                                                 Boolean enabled,
                                                 Map<String, Boolean> toggles) {
        if (deliveryMode != null && !deliveryMode.isBlank()) {
            String dm = deliveryMode.trim().toUpperCase();
            if (!"WEBHOOK".equals(dm) && !"BOT_API".equals(dm)) {
                throw new IllegalArgumentException("deliveryMode must be WEBHOOK or BOT_API");
            }
            this.runtimeDeliveryMode = dm;
        }
        if (channel != null && !channel.isBlank()) {
            String ch = channel.trim();
            this.runtimeChannel = ch.startsWith("#") || ch.startsWith("C") ? ch : "#" + ch;
        }
        if (botToken != null && !botToken.isBlank()) {
            this.runtimeBotToken = botToken.trim();
        }
        if (toggles != null) {
            for (Map.Entry<String, Boolean> entry : toggles.entrySet()) {
                if (ALL_EVENT_TYPES.contains(entry.getKey()) && entry.getValue() != null) {
                    eventToggles.put(entry.getKey(), entry.getValue());
                }
            }
        }

        IntegrationConfig cfg = integrationConfigRepository.findByIntegrationKey("SLACK")
                .orElseGet(() -> {
                    IntegrationConfig c = new IntegrationConfig();
                    c.setIntegrationKey("SLACK");
                    c.setDisplayName("Slack Notifications");
                    return c;
                });

        if (webhookUrl != null && !webhookUrl.isBlank()) {
            String cleanUrl = webhookUrl.trim();
            if (!cleanUrl.startsWith("https://hooks.slack.com/") && !cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                throw new IllegalArgumentException("Slack Webhook URL must start with https://hooks.slack.com/services/...");
            }
            cfg.setEndpointUrl(cleanUrl);
            cfg.setSecretConfigured(true);
        }
        if (this.runtimeBotToken != null && !this.runtimeBotToken.isBlank()) {
            cfg.setSecretConfigured(true);
        }
        if (enabled != null) {
            cfg.setEnabled(enabled);
        }

        boolean hasCreds = !resolveWebhookUrl().isBlank() || !resolveBotToken().isBlank();
        cfg.setConnectionStatus(hasCreds ? "CONFIGURED" : "NOT_CONFIGURED");
        cfg.setMode(hasCreds ? "LIVE" : "LOCAL_DEV_MODE");
        cfg.setLastError(null);
        cfg.setUpdatedAt(Instant.now());
        integrationConfigRepository.save(cfg);

        auditLogService.log("SLACK_CONFIG_UPDATED", "INTEGRATION_CONFIG", "SLACK",
                "Updated Slack integration: mode=" + runtimeDeliveryMode + ", channel=" + resolveChannel() + ", configured=" + hasCreds);
        return getSlackConfig();
    }

    public SlackNotification sendNotification(String eventType, String title, String messageBody, String severity) {
        return sendNotification(eventType, title, messageBody, severity, null, false);
    }

    public SlackNotification sendNotification(String eventType,
                                              String title,
                                              String messageBody,
                                              String severity,
                                              String overrideChannel,
                                              boolean forceSend) {
        String channel = (overrideChannel != null && !overrideChannel.isBlank()) ? overrideChannel.trim() : resolveChannel();
        String effectiveSeverity = (severity != null && !severity.isBlank()) ? severity.toUpperCase() : "INFO";

        SlackNotification record = new SlackNotification();
        record.setEventType(eventType);
        record.setChannel(channel);
        record.setTitle(title);
        record.setMessageBody(messageBody);
        record.setSeverity(effectiveSeverity);
        record.setSentAt(Instant.now());

        // Respect event toggles unless forced (e.g., manual test or custom alert)
        boolean eventEnabled = forceSend || eventToggles.getOrDefault(eventType, true);
        boolean integrationEnabled = forceSend || integrationConfigRepository.findByIntegrationKey("SLACK")
                .map(IntegrationConfig::isEnabled).orElse(true);

        if (!eventEnabled || !integrationEnabled) {
            record.setDeliveryStatus("SUPPRESSED");
            record.setErrorMessage("Event notification disabled in Slack settings.");
            return repository.save(record);
        }

        String webhookUrl = resolveWebhookUrl();
        String botToken = resolveBotToken();

        if ("BOT_API".equals(runtimeDeliveryMode) && !botToken.isBlank()) {
            return deliverViaBotApi(record, botToken, channel);
        }
        if (!webhookUrl.isBlank()) {
            return deliverViaWebhook(record, webhookUrl);
        }

        record.setDeliveryStatus("LOCAL_DEV_LOGGED");
        record.setErrorMessage("Slack Webhook URL or Bot Token not configured yet — message stored in local alert log.");
        updateIntegrationStatus("NOT_CONFIGURED", "LOCAL_DEV_MODE", null);
        return repository.save(record);
    }

    private SlackNotification deliverViaWebhook(SlackNotification record, String webhookUrl) {
        try {
            Map<String, Object> payload = buildBlockKitPayload(record, null);
            ResponseEntity<String> response = restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);

            record.setHttpStatusCode(response.getStatusCode().value());
            if (response.getStatusCode().is2xxSuccessful()) {
                record.setDeliveryStatus("SENT");
                record.setErrorMessage(null);
                updateIntegrationStatus("CONNECTED", "LIVE", null);
            } else {
                record.setDeliveryStatus("FAILED");
                record.setErrorMessage("Slack webhook returned HTTP " + response.getStatusCode().value());
                updateIntegrationStatus("ERROR", "LIVE", record.getErrorMessage());
            }
        } catch (Exception ex) {
            record.setDeliveryStatus("FAILED");
            record.setErrorMessage("Webhook delivery failed: " + ex.getMessage());
            updateIntegrationStatus("ERROR", "LIVE", record.getErrorMessage());
        }
        return repository.save(record);
    }

    private SlackNotification deliverViaBotApi(SlackNotification record, String botToken, String channel) {
        try {
            Map<String, Object> payload = buildBlockKitPayload(record, channel);
            ResponseEntity<String> response = restClient.post()
                    .uri("https://slack.com/api/chat.postMessage")
                    .header("Authorization", "Bearer " + botToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);

            record.setHttpStatusCode(response.getStatusCode().value());
            JsonNode json = objectMapper.readTree(response.getBody() != null ? response.getBody() : "{}");
            if (response.getStatusCode().is2xxSuccessful() && json.path("ok").asBoolean(false)) {
                record.setDeliveryStatus("SENT");
                record.setErrorMessage(null);
                updateIntegrationStatus("CONNECTED", "LIVE", null);
            } else {
                String slackErr = json.path("error").asText("HTTP " + response.getStatusCode().value());
                record.setDeliveryStatus("FAILED");
                record.setErrorMessage("Slack Bot API error: " + slackErr);
                updateIntegrationStatus("ERROR", "LIVE", record.getErrorMessage());
            }
        } catch (Exception ex) {
            record.setDeliveryStatus("FAILED");
            record.setErrorMessage("Slack Bot API delivery failed: " + ex.getMessage());
            updateIntegrationStatus("ERROR", "LIVE", record.getErrorMessage());
        }
        return repository.save(record);
    }

    /**
     * Constructs a rich Slack Block Kit message with severity color bar, header, metadata fields, and footer.
     */
    public Map<String, Object> buildBlockKitPayload(SlackNotification record, String channelForBotApi) {
        String color = switch (record.getSeverity()) {
            case "HIGH", "CRITICAL" -> "#E11D48";
            case "WARNING" -> "#F59E0B";
            default -> "#10B981";
        };
        String badge = switch (record.getSeverity()) {
            case "HIGH", "CRITICAL" -> ":rotating_light:";
            case "WARNING" -> ":warning:";
            default -> ":seedling:";
        };

        List<Map<String, Object>> blocks = new ArrayList<>();
        blocks.add(Map.of(
                "type", "header",
                "text", Map.of("type", "plain_text", "text", record.getTitle(), "emoji", true)
        ));
        blocks.add(Map.of(
                "type", "section",
                "fields", List.of(
                        Map.of("type", "mrkdwn", "text", "*Event:*\n`" + record.getEventType() + "`"),
                        Map.of("type", "mrkdwn", "text", "*Severity:*\n" + badge + " *" + record.getSeverity() + "*"),
                        Map.of("type", "mrkdwn", "text", "*Channel:*\n" + record.getChannel()),
                        Map.of("type", "mrkdwn", "text", "*Timestamp:*\n" + UTC_FMT.format(record.getSentAt()))
                )
        ));
        blocks.add(Map.of(
                "type", "section",
                "text", Map.of("type", "mrkdwn", "text", "```" + record.getMessageBody() + "```")
        ));
        blocks.add(Map.of(
                "type", "context",
                "elements", List.of(
                        Map.of("type", "mrkdwn", "text", "GREENPULSE — *Build Smarter. Deploy Greener.* | Sustainability & GreenOps Intelligence")
                )
        ));

        Map<String, Object> payload = new LinkedHashMap<>();
        if (channelForBotApi != null && !channelForBotApi.isBlank()) {
            payload.put("channel", channelForBotApi);
        }
        payload.put("text", record.getTitle() + " — " + record.getMessageBody());
        payload.put("attachments", List.of(Map.of("color", color, "blocks", blocks)));
        return payload;
    }

    public List<SlackNotification> getRecentNotifications() {
        return repository.findTop100ByOrderBySentAtDesc();
    }

    private String resolveWebhookUrl() {
        Optional<String> dbUrl = integrationConfigRepository.findByIntegrationKey("SLACK")
                .map(IntegrationConfig::getEndpointUrl)
                .filter(u -> u != null && !u.isBlank());
        if (dbUrl.isPresent()) return dbUrl.get().trim();
        String envUrl = properties.getIntegrations().getSlack().getWebhookUrl();
        return envUrl != null ? envUrl.trim() : "";
    }

    private String resolveBotToken() {
        if (runtimeBotToken != null && !runtimeBotToken.isBlank()) return runtimeBotToken.trim();
        String envToken = System.getenv("GREENPULSE_SLACK_BOT_TOKEN");
        return envToken != null ? envToken.trim() : "";
    }

    private String resolveChannel() {
        if (runtimeChannel != null && !runtimeChannel.isBlank()) return runtimeChannel;
        String envCh = properties.getIntegrations().getSlack().getChannel();
        return (envCh != null && !envCh.isBlank()) ? envCh : "#greenpulse-alerts";
    }

    private String maskSecret(String secret) {
        if (secret == null || secret.isBlank()) return "";
        if (secret.length() <= 16) return "••••••••";
        return secret.substring(0, 12) + "••••••••" + secret.substring(secret.length() - 4);
    }

    private void updateIntegrationStatus(String status, String mode, String error) {
        integrationConfigRepository.findByIntegrationKey("SLACK").ifPresent(cfg -> {
            cfg.setConnectionStatus(status);
            cfg.setMode(mode);
            cfg.setLastCheckedAt(Instant.now());
            cfg.setLastError(error != null && error.length() > 240 ? error.substring(0, 240) : error);
            integrationConfigRepository.save(cfg);
        });
    }
}
