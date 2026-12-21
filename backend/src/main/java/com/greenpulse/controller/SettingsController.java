package com.greenpulse.controller;

import com.greenpulse.model.AuditLog;
import com.greenpulse.model.IntegrationConfig;
import com.greenpulse.model.SlackNotification;
import com.greenpulse.service.AuditLogService;
import com.greenpulse.service.SettingsIntegrationService;
import com.greenpulse.service.SlackNotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final SettingsIntegrationService settingsService;
    private final SlackNotificationService slackService;
    private final AuditLogService auditLogService;

    public SettingsController(SettingsIntegrationService settingsService,
                              SlackNotificationService slackService,
                              AuditLogService auditLogService) {
        this.settingsService = settingsService;
        this.slackService = slackService;
        this.auditLogService = auditLogService;
    }

    public record UpdateIntegrationRequest(String endpointUrl, String username, String apiToken, boolean enabled) {}

    @GetMapping("/integrations")
    public ResponseEntity<List<IntegrationConfig>> listIntegrations(@RequestParam(defaultValue = "false") boolean refresh) {
        return ResponseEntity.ok(settingsService.listIntegrations(refresh));
    }

    @PostMapping("/integrations/refresh")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<List<IntegrationConfig>> refreshAll() {
        return ResponseEntity.ok(settingsService.refreshAllStatuses());
    }

    @PutMapping("/integrations/{key}")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<IntegrationConfig> updateIntegration(@PathVariable String key,
                                                               @RequestBody UpdateIntegrationRequest req) {
        return ResponseEntity.ok(settingsService.updateIntegration(key, req.endpointUrl(), req.username(), req.apiToken(), req.enabled()));
    }

    @PostMapping("/integrations/{key}/test")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<Map<String, Object>> testIntegration(@PathVariable String key) {
        return ResponseEntity.ok(settingsService.testIntegration(key));
    }

    @GetMapping("/slack-notifications")
    public ResponseEntity<List<SlackNotification>> listSlackNotifications() {
        return ResponseEntity.ok(slackService.getRecentNotifications());
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','SUSTAINABILITY_ANALYST')")
    public ResponseEntity<List<AuditLog>> listAuditLogs() {
        return ResponseEntity.ok(auditLogService.getRecentLogs());
    }
}
