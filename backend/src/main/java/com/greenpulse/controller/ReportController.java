package com.greenpulse.controller;

import com.greenpulse.service.DashboardAnalyticsService;
import com.greenpulse.service.ReportGenerationService;
import com.greenpulse.service.SlackNotificationService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportGenerationService reportService;
    private final DashboardAnalyticsService analyticsService;
    private final SlackNotificationService slackService;

    public ReportController(ReportGenerationService reportService,
                            DashboardAnalyticsService analyticsService,
                            SlackNotificationService slackService) {
        this.reportService = reportService;
        this.analyticsService = analyticsService;
        this.slackService = slackService;
    }

    @GetMapping("/csv")
    public ResponseEntity<byte[]> downloadCsv() {
        byte[] csv = reportService.generateCsvReport();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"greenpulse-sustainability-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> downloadPdf() {
        byte[] pdf = reportService.generatePdfReport();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"greenpulse-sustainability-report.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/weekly-slack")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','SUSTAINABILITY_ANALYST')")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> dispatchWeeklySlackSummary() {
        Map<String, Object> summary = analyticsService.getCommandCenterSummary();
        Map<String, Object> kpis = (Map<String, Object>) summary.get("kpis");
        var sent = slackService.sendNotification(
                "WEEKLY_SUSTAINABILITY_REPORT",
                "GREENPULSE WEEKLY SUSTAINABILITY REPORT",
                String.format("Applications: %s | Containers: %s | Builds: %s\nTotal Est. Electricity: %s kWh\nTotal Est. Carbon: %s gCO2e\nWorkload-Normalized Est. Avoided: %s gCO2e\nOpen Optimization Opportunities: %s\nMethodology: %s",
                        kpis.get("totalApplications"), kpis.get("totalContainers"), kpis.get("totalBuilds"),
                        kpis.get("estimatedElectricityKwh"), kpis.get("estimatedCarbonGco2e"),
                        kpis.get("estimatedEmissionsAvoidedGco2e"), kpis.get("optimizationOpportunities"),
                        kpis.get("methodologyVersion")),
                "INFO"
        );
        return ResponseEntity.ok(Map.of(
                "notificationId", sent.getId(),
                "deliveryStatus", sent.getDeliveryStatus(),
                "channel", sent.getChannel(),
                "message", sent.getErrorMessage() != null ? sent.getErrorMessage() : "Weekly sustainability report sent to Slack."
        ));
    }
}
