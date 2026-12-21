package com.greenpulse.service;

import com.greenpulse.model.*;
import com.greenpulse.repository.*;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class ReportGenerationService {

    private final DashboardAnalyticsService analyticsService;
    private final JenkinsBuildRepository buildRepo;
    private final DeploymentRepository deploymentRepo;
    private final OptimizationActionRepository actionRepo;
    private final CarbonCalculationService carbonService;
    private final AuditLogService auditLogService;

    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    public ReportGenerationService(DashboardAnalyticsService analyticsService,
                                   JenkinsBuildRepository buildRepo,
                                   DeploymentRepository deploymentRepo,
                                   OptimizationActionRepository actionRepo,
                                   CarbonCalculationService carbonService,
                                   AuditLogService auditLogService) {
        this.analyticsService = analyticsService;
        this.buildRepo = buildRepo;
        this.deploymentRepo = deploymentRepo;
        this.actionRepo = actionRepo;
        this.carbonService = carbonService;
        this.auditLogService = auditLogService;
    }

    @SuppressWarnings("unchecked")
    public byte[] generateCsvReport() {
        Map<String, Object> summary = analyticsService.getCommandCenterSummary();
        Map<String, Object> kpis = (Map<String, Object>) summary.get("kpis");
        CarbonMethodologyConfig methodology = carbonService.getActiveMethodology();

        StringBuilder sb = new StringBuilder();
        sb.append("GREENPULSE SUSTAINABILITY REPORT\n");
        sb.append("Generated At,").append(ISO_FMT.format(Instant.now())).append("\n");
        sb.append("Methodology Version,").append(escapeCsv(methodology.getVersion())).append("\n");
        sb.append("Data Classification,\"Measured resource telemetry + Estimated energy/carbon outputs (not direct wattmeter readings)\"\n\n");

        sb.append("SUMMARY METRICS\n");
        sb.append("Metric,Value,Unit,Classification\n");
        sb.append("Applications Monitored,").append(kpis.get("totalApplications")).append(",count,Measured\n");
        sb.append("Docker Containers Monitored,").append(kpis.get("totalContainers")).append(",count,Measured\n");
        sb.append("Jenkins Builds Recorded,").append(kpis.get("totalBuilds")).append(",count,Measured\n");
        sb.append("Total Estimated Electricity,").append(kpis.get("estimatedElectricityKwh")).append(",kWh,Estimated\n");
        sb.append("Total Estimated Carbon Emissions,").append(kpis.get("estimatedCarbonGco2e")).append(",gCO2e,Estimated\n");
        sb.append("Avg Carbon per Build,").append(kpis.get("carbonPerBuildGco2e")).append(",gCO2e,Estimated\n");
        sb.append("Avg Carbon per Deployment,").append(kpis.get("carbonPerDeploymentGco2e")).append(",gCO2e,Estimated\n");
        sb.append("Workload-Normalized Estimated Avoided Carbon,").append(kpis.get("estimatedEmissionsAvoidedGco2e")).append(",gCO2e,Estimated\n\n");

        sb.append("JENKINS PIPELINE BUILDS\n");
        sb.append("Build ID,Application,Job,Build #,Branch,Status,Duration (s),Avg CPU %,Est. Energy (kWh),Est. Carbon (gCO2e),Source\n");
        for (JenkinsBuild b : buildRepo.findAllByOrderByStartedAtDesc()) {
            sb.append(b.getId()).append(",")
                    .append(escapeCsv(b.getApplication().getName())).append(",")
                    .append(escapeCsv(b.getJobName())).append(",")
                    .append(b.getBuildNumber()).append(",")
                    .append(escapeCsv(b.getBranch())).append(",")
                    .append(b.getStatus()).append(",")
                    .append(b.getDurationSeconds()).append(",")
                    .append(b.getAvgCpuPercent() != null ? b.getAvgCpuPercent() : 0).append(",")
                    .append(b.getEstimatedEnergyKwh()).append(",")
                    .append(b.getEstimatedCarbonGco2e()).append(",")
                    .append(b.getDataSource()).append("\n");
        }

        sb.append("\nDEPLOYMENTS\n");
        sb.append("Deployment ID,Application,Environment,Version,Status,Urgent Patch,Grid Intensity (gCO2e/kWh),Est. Energy (kWh),Est. Carbon (gCO2e)\n");
        for (Deployment d : deploymentRepo.findAllByOrderByCreatedAtDesc()) {
            sb.append(d.getId()).append(",")
                    .append(escapeCsv(d.getApplication().getName())).append(",")
                    .append(escapeCsv(d.getEnvironment().getName())).append(",")
                    .append(escapeCsv(d.getVersionTag())).append(",")
                    .append(d.getStatus()).append(",")
                    .append(d.isUrgentOrSecurityPatch()).append(",")
                    .append(d.getCarbonIntensityAtDeploy()).append(",")
                    .append(d.getEstimatedEnergyKwh()).append(",")
                    .append(d.getEstimatedCarbonGco2e()).append("\n");
        }

        sb.append("\nEXECUTED OPTIMIZATION ACTIONS (WORKLOAD-NORMALIZED ESTIMATES)\n");
        sb.append("Action ID,Resource,Category,Before Carbon (gCO2e),After Carbon (gCO2e),Workload Norm Factor,Est. Avoided (gCO2e),Executed By\n");
        for (OptimizationAction a : actionRepo.findAllByOrderByExecutedAtDesc()) {
            sb.append(a.getId()).append(",")
                    .append(escapeCsv(a.getRecommendation().getAffectedResource())).append(",")
                    .append(escapeCsv(a.getActionType())).append(",")
                    .append(a.getBeforeCarbonGco2e()).append(",")
                    .append(a.getAfterCarbonGco2e()).append(",")
                    .append(a.getWorkloadNormalizationFactor()).append(",")
                    .append(a.getEstimatedAvoidedGco2e()).append(",")
                    .append(escapeCsv(a.getExecutedBy())).append("\n");
        }

        auditLogService.log("REPORT_EXPORTED", "SUSTAINABILITY_REPORT", "CSV", "Generated CSV sustainability report");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    public byte[] generatePdfReport() {
        Map<String, Object> summary = analyticsService.getCommandCenterSummary();
        Map<String, Object> kpis = (Map<String, Object>) summary.get("kpis");
        List<Map<String, Object>> appComp = (List<Map<String, Object>>) summary.get("applicationCarbonComparison");
        CarbonMethodologyConfig methodology = carbonService.getActiveMethodology();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 40, 36);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, new Color(16, 120, 72));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
            Font headingFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, new Color(20, 83, 45));
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);

            doc.add(new Paragraph("GREENPULSE — Sustainability & Carbon Intelligence Report", titleFont));
            doc.add(new Paragraph("Build Smarter. Deploy Greener. | Generated: " + ISO_FMT.format(Instant.now()), subFont));
            doc.add(new Paragraph("Methodology: " + methodology.getVersion() + " (" + methodology.getName() + ")", subFont));
            doc.add(new Paragraph(" "));

            Paragraph disclaimer = new Paragraph(
                    "Transparency Notice: Resource metrics (CPU, memory, duration) reflect measured or local-dev telemetry. " +
                    "Electricity (kWh), carbon emissions (gCO2e), and avoided emissions are model-based estimates calculated via " +
                    "E(kWh) = P_avg(W) * t(h) / 1000 and CO2e(g) = E(kWh) * Intensity(gCO2e/kWh), not direct hardware wattmeter readings.",
                    FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, Color.DARK_GRAY));
            doc.add(disclaimer);
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("1. Executive Environmental Summary", headingFont));
            doc.add(new Paragraph(" "));
            PdfPTable kpiTable = new PdfPTable(3);
            kpiTable.setWidthPercentage(100);
            addHeaderCells(kpiTable, boldFont, "Metric", "Value", "Classification");
            addRow(kpiTable, bodyFont, "Applications / Containers Monitored", kpis.get("totalApplications") + " apps / " + kpis.get("totalContainers") + " containers", "Measured");
            addRow(kpiTable, bodyFont, "Total Jenkins Builds Recorded", String.valueOf(kpis.get("totalBuilds")), "Measured");
            addRow(kpiTable, bodyFont, "Total Estimated Electricity", kpis.get("estimatedElectricityKwh") + " kWh", "Estimated");
            addRow(kpiTable, bodyFont, "Total Estimated Carbon Footprint", kpis.get("estimatedCarbonGco2e") + " gCO2e", "Estimated");
            addRow(kpiTable, bodyFont, "Average Carbon per Build / Deploy", kpis.get("carbonPerBuildGco2e") + " / " + kpis.get("carbonPerDeploymentGco2e") + " gCO2e", "Estimated");
            addRow(kpiTable, bodyFont, "Estimated Avoided Carbon (Workload-Normalized)", kpis.get("estimatedEmissionsAvoidedGco2e") + " gCO2e", "Estimated");
            doc.add(kpiTable);
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("2. Application-Wise Carbon Footprint Comparison", headingFont));
            doc.add(new Paragraph(" "));
            PdfPTable appTable = new PdfPTable(3);
            appTable.setWidthPercentage(100);
            addHeaderCells(appTable, boldFont, "Application", "Estimated Energy (kWh)", "Estimated Carbon (gCO2e)");
            for (Map<String, Object> row : appComp) {
                addRow(appTable, bodyFont,
                        String.valueOf(row.get("application")),
                        String.valueOf(row.get("energyKwh")),
                        String.valueOf(row.get("carbonGco2e")));
            }
            doc.add(appTable);
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("3. Executed Optimization Outcomes (Before vs After)", headingFont));
            doc.add(new Paragraph(" "));
            PdfPTable optTable = new PdfPTable(5);
            optTable.setWidthPercentage(100);
            addHeaderCells(optTable, boldFont, "Resource", "Category", "Before (gCO2e)", "After (gCO2e)", "Est. Avoided (gCO2e)");
            List<OptimizationAction> actions = actionRepo.findAllByOrderByExecutedAtDesc();
            if (actions.isEmpty()) {
                addRow(optTable, bodyFont, "No executed optimizations yet", "-", "-", "-", "-");
            } else {
                for (OptimizationAction a : actions) {
                    addRow(optTable, bodyFont,
                            a.getRecommendation().getAffectedResource(),
                            a.getActionType(),
                            String.valueOf(a.getBeforeCarbonGco2e()),
                            String.valueOf(a.getAfterCarbonGco2e()),
                            String.valueOf(a.getEstimatedAvoidedGco2e()));
                }
            }
            doc.add(optTable);

            doc.close();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate PDF report: " + ex.getMessage(), ex);
        }

        auditLogService.log("REPORT_EXPORTED", "SUSTAINABILITY_REPORT", "PDF", "Generated PDF sustainability report");
        return out.toByteArray();
    }

    private void addHeaderCells(PdfPTable table, Font font, String... headers) {
        Color bg = new Color(20, 83, 45);
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, font));
            cell.setBackgroundColor(bg);
            cell.setPadding(6);
            table.addCell(cell);
        }
    }

    private void addRow(PdfPTable table, Font font, String... values) {
        for (String v : values) {
            PdfPCell cell = new PdfPCell(new Phrase(v != null ? v : "", font));
            cell.setPadding(5);
            table.addCell(cell);
        }
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
