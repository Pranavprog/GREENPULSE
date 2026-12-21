package com.greenpulse.controller;

import com.greenpulse.model.SlackNotification;
import com.greenpulse.service.DashboardAnalyticsService;
import com.greenpulse.service.SlackNotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/slack")
public class SlackController {

    private final SlackNotificationService slackService;
    private final DashboardAnalyticsService analyticsService;

    public SlackController(SlackNotificationService slackService,
                           DashboardAnalyticsService analyticsService) {
        this.slackService = slackService;
        this.analyticsService = analyticsService;
    }

    public record UpdateSlackConfigRequest(
            String deliveryMode,
            String webhookUrl,
            String botToken,
            String channel,
            Boolean enabled,
            Map<String, Boolean> eventToggles
    ) {}

    public record SendCustomAlertRequest(
            String eventType,
            String title,
            String messageBody,
            String severity,
            String channel
    ) {}

    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> getConfig() {
        return ResponseEntity.ok(slackService.getSlackConfig());
    }

    @PutMapping("/config")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<Map<String, Object>> updateConfig(@RequestBody UpdateSlackConfigRequest req) {
        return ResponseEntity.ok(slackService.updateSlackConfig(
                req.deliveryMode(), req.webhookUrl(), req.botToken(), req.channel(), req.enabled(), req.eventToggles()
        ));
    }

    @PostMapping("/test")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','SUSTAINABILITY_ANALYST')")
    public ResponseEntity<SlackNotification> sendTestNotification() {
        SlackNotification sent = slackService.sendNotification(
                "SLACK_CONNECTION_TEST",
                "GREENPULSE CONNECTED — Test Alert",
                "GREENPULSE Slack integration is verified and active.\n" +
                "Notifications will stream for Jenkins builds, Docker resource thresholds, optimization approvals, deployments, rollbacks, and weekly sustainability digests.",
                "INFO",
                null,
                true
        );
        return ResponseEntity.ok(sent);
    }

    @PostMapping("/send-sample-alert")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','SUSTAINABILITY_ANALYST')")
    public ResponseEntity<SlackNotification> sendSampleStudentServiceAlert() {
        SlackNotification sent = slackService.sendNotification(
                "DOCKER_THRESHOLD_ALERT",
                "GREENPULSE ALERT — Excessive Memory Allocation",
                "Application: Student-Service\n" +
                "Issue: Excessive memory allocation detected.\n" +
                "Current allocation: 2 GB\n" +
                "Average utilization: 25%\n" +
                "Recommendation: Review memory allocation and workload performance.\n" +
                "Estimated carbon optimization opportunity: Pending validation.",
                "WARNING",
                null,
                true
        );
        return ResponseEntity.ok(sent);
    }

    @PostMapping("/send-custom")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','SUSTAINABILITY_ANALYST')")
    public ResponseEntity<SlackNotification> sendCustomAlert(@RequestBody SendCustomAlertRequest req) {
        String event = (req.eventType() != null && !req.eventType().isBlank()) ? req.eventType() : "HIGH_CARBON_ESTIMATION";
        String title = (req.title() != null && !req.title().isBlank()) ? req.title() : "GREENPULSE ALERT";
        String body = (req.messageBody() != null && !req.messageBody().isBlank()) ? req.messageBody() : "Custom GreenOps sustainability notification.";
        String sev = (req.severity() != null && !req.severity().isBlank()) ? req.severity() : "INFO";
        return ResponseEntity.ok(slackService.sendNotification(event, title, body, sev, req.channel(), true));
    }

    @PostMapping("/weekly-report")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','SUSTAINABILITY_ANALYST')")
    @SuppressWarnings("unchecked")
    public ResponseEntity<SlackNotification> sendWeeklyReport() {
        Map<String, Object> summary = analyticsService.getCommandCenterSummary();
        Map<String, Object> kpis = (Map<String, Object>) summary.get("kpis");
        SlackNotification sent = slackService.sendNotification(
                "WEEKLY_SUSTAINABILITY_REPORT",
                "GREENPULSE WEEKLY SUSTAINABILITY REPORT",
                String.format("Applications Monitored: %s | Docker Containers: %s | Jenkins Builds: %s\n" +
                                "Total Estimated Electricity: %s kWh\n" +
                                "Total Estimated Carbon: %s gCO2e\n" +
                                "Workload-Normalized Est. Avoided: %s gCO2e\n" +
                                "Open Optimization Opportunities: %s\n" +
                                "Methodology: %s",
                        kpis.get("totalApplications"), kpis.get("totalContainers"), kpis.get("totalBuilds"),
                        kpis.get("estimatedElectricityKwh"), kpis.get("estimatedCarbonGco2e"),
                        kpis.get("estimatedEmissionsAvoidedGco2e"), kpis.get("optimizationOpportunities"),
                        kpis.get("methodologyVersion")),
                "INFO",
                null,
                true
        );
        return ResponseEntity.ok(sent);
    }

    @GetMapping("/notifications")
    public ResponseEntity<List<SlackNotification>> listNotifications() {
        return ResponseEntity.ok(slackService.getRecentNotifications());
    }
}
