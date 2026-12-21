package com.greenpulse.service;

import com.greenpulse.model.*;
import com.greenpulse.repository.*;
import org.springframework.stereotype.Service;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class DashboardAnalyticsService {

    private final ApplicationRepository appRepo;
    private final DockerContainerRepository containerRepo;
    private final JenkinsBuildRepository buildRepo;
    private final DeploymentRepository deploymentRepo;
    private final EnergyEstimateRepository energyRepo;
    private final CarbonEstimateRepository carbonRepo;
    private final ResourceMetricRepository metricRepo;
    private final OptimizationRecommendationRepository recRepo;
    private final OptimizationActionRepository actionRepo;
    private final CarbonIntensityRecordRepository intensityRepo;
    private final CarbonCalculationService carbonService;

    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("MMM dd").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM").withZone(ZoneOffset.UTC);

    public DashboardAnalyticsService(ApplicationRepository appRepo,
                                     DockerContainerRepository containerRepo,
                                     JenkinsBuildRepository buildRepo,
                                     DeploymentRepository deploymentRepo,
                                     EnergyEstimateRepository energyRepo,
                                     CarbonEstimateRepository carbonRepo,
                                     ResourceMetricRepository metricRepo,
                                     OptimizationRecommendationRepository recRepo,
                                     OptimizationActionRepository actionRepo,
                                     CarbonIntensityRecordRepository intensityRepo,
                                     CarbonCalculationService carbonService) {
        this.appRepo = appRepo;
        this.containerRepo = containerRepo;
        this.buildRepo = buildRepo;
        this.deploymentRepo = deploymentRepo;
        this.energyRepo = energyRepo;
        this.carbonRepo = carbonRepo;
        this.metricRepo = metricRepo;
        this.recRepo = recRepo;
        this.actionRepo = actionRepo;
        this.intensityRepo = intensityRepo;
        this.carbonService = carbonService;
    }

    public Map<String, Object> getCommandCenterSummary() {
        List<ApplicationEntity> apps = appRepo.findAll();
        List<DockerContainer> containers = containerRepo.findAll();
        List<JenkinsBuild> builds = buildRepo.findAllByOrderByStartedAtDesc();
        List<Deployment> deployments = deploymentRepo.findAllByOrderByCreatedAtDesc();
        List<CarbonEstimate> carbonEstimates = carbonRepo.findAllByOrderByEstimatedAtDesc();
        List<EnergyEstimate> energyEstimates = energyRepo.findAllByOrderByCalculatedAtDesc();
        List<OptimizationRecommendation> recs = recRepo.findAllByOrderByCreatedAtDesc();
        List<OptimizationAction> actions = actionRepo.findAllByOrderByExecutedAtDesc();
        List<ResourceMetric> metrics = metricRepo.findAllByOrderByMeasuredAtAsc();

        double totalEnergyKwh = energyEstimates.stream().mapToDouble(EnergyEstimate::getElectricityKwh).sum();
        double totalCarbonGco2e = carbonEstimates.stream().mapToDouble(CarbonEstimate::getCarbonEmissionsGco2e).sum();

        double avgCarbonPerBuild = builds.isEmpty() ? 0.0
                : builds.stream().mapToDouble(JenkinsBuild::getEstimatedCarbonGco2e).average().orElse(0.0);
        double avgCarbonPerDeployment = deployments.isEmpty() ? 0.0
                : deployments.stream().mapToDouble(Deployment::getEstimatedCarbonGco2e).average().orElse(0.0);

        double avgCpuUtil = containers.stream().filter(c -> "RUNNING".equalsIgnoreCase(c.getStatus()))
                .mapToDouble(DockerContainer::getCpuUsagePercent).average().orElse(0.0);
        double avgMemUtil = containers.stream().filter(c -> "RUNNING".equalsIgnoreCase(c.getStatus()))
                .mapToDouble(DockerContainer::getMemoryUtilizationPercent).average().orElse(0.0);

        long openOptimizations = recs.stream().filter(r -> "PENDING_APPROVAL".equalsIgnoreCase(r.getApprovalStatus())).count();
        double estimatedAvoidedGco2e = actions.stream().mapToDouble(OptimizationAction::getEstimatedAvoidedGco2e).sum();
        double potentialMonthlyAvoidableGco2e = recs.stream()
                .filter(r -> "PENDING_APPROVAL".equalsIgnoreCase(r.getApprovalStatus()))
                .mapToDouble(OptimizationRecommendation::getEstimatedCarbonSavingsGco2eMonthly).sum();

        Deployment latestDeploy = deployments.isEmpty() ? null : deployments.get(0);

        Map<String, Object> kpis = new LinkedHashMap<>();
        kpis.put("totalApplications", apps.size());
        kpis.put("totalContainers", containers.size());
        kpis.put("runningContainers", containers.stream().filter(c -> "RUNNING".equalsIgnoreCase(c.getStatus())).count());
        kpis.put("totalBuilds", builds.size());
        kpis.put("totalDeployments", deployments.size());
        kpis.put("estimatedElectricityKwh", round(totalEnergyKwh, 4));
        kpis.put("estimatedCarbonGco2e", round(totalCarbonGco2e, 2));
        kpis.put("carbonPerBuildGco2e", round(avgCarbonPerBuild, 3));
        kpis.put("carbonPerDeploymentGco2e", round(avgCarbonPerDeployment, 3));
        kpis.put("avgCpuUtilizationPercent", round(avgCpuUtil, 1));
        kpis.put("avgMemoryUtilizationPercent", round(avgMemUtil, 1));
        kpis.put("optimizationOpportunities", openOptimizations);
        kpis.put("estimatedEmissionsAvoidedGco2e", round(estimatedAvoidedGco2e, 2));
        kpis.put("potentialMonthlySavingsGco2e", round(potentialMonthlyAvoidableGco2e, 2));
        kpis.put("latestDeploymentStatus", latestDeploy != null ? latestDeploy.getStatus() : "NONE");
        kpis.put("latestDeploymentApp", latestDeploy != null ? latestDeploy.getApplication().getName() + " " + latestDeploy.getVersionTag() : "N/A");
        kpis.put("methodologyVersion", carbonService.getActiveMethodology().getVersion());

        // Daily energy & carbon series
        Map<String, double[]> dailyMap = new LinkedHashMap<>();
        List<CarbonEstimate> chronoCarbon = new ArrayList<>(carbonEstimates);
        chronoCarbon.sort(Comparator.comparing(CarbonEstimate::getEstimatedAt));
        for (CarbonEstimate ce : chronoCarbon) {
            String day = DAY_FMT.format(ce.getEstimatedAt());
            double[] pair = dailyMap.computeIfAbsent(day, k -> new double[2]);
            pair[0] += ce.getElectricityKwh();
            pair[1] += ce.getCarbonEmissionsGco2e();
        }
        List<Map<String, Object>> dailySeries = dailyMap.entrySet().stream().map(e -> {
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("date", e.getKey());
            pt.put("energyKwh", round(e.getValue()[0], 4));
            pt.put("carbonGco2e", round(e.getValue()[1], 2));
            return pt;
        }).toList();

        // Monthly trend
        Map<String, double[]> monthlyMap = new LinkedHashMap<>();
        for (CarbonEstimate ce : chronoCarbon) {
            String month = MONTH_FMT.format(ce.getEstimatedAt());
            double[] pair = monthlyMap.computeIfAbsent(month, k -> new double[2]);
            pair[0] += ce.getElectricityKwh();
            pair[1] += ce.getCarbonEmissionsGco2e();
        }
        List<Map<String, Object>> monthlyTrend = monthlyMap.entrySet().stream().map(e -> {
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("month", e.getKey());
            pt.put("energyKwh", round(e.getValue()[0], 4));
            pt.put("carbonGco2e", round(e.getValue()[1], 2));
            return pt;
        }).toList();

        // CPU & Memory trend from ResourceMetric
        Map<String, List<ResourceMetric>> metricsByDay = new LinkedHashMap<>();
        for (ResourceMetric rm : metrics) {
            String day = DAY_FMT.format(rm.getMeasuredAt());
            metricsByDay.computeIfAbsent(day, k -> new ArrayList<>()).add(rm);
        }
        List<Map<String, Object>> resourceTrend = metricsByDay.entrySet().stream().map(e -> {
            double cpu = e.getValue().stream().mapToDouble(ResourceMetric::getCpuUtilizationPercent).average().orElse(0.0);
            double memPct = e.getValue().stream()
                    .mapToDouble(m -> m.getMemoryLimitMb() > 0 ? (m.getMemoryUsageMb() / m.getMemoryLimitMb()) * 100.0 : 0.0)
                    .average().orElse(0.0);
            double memMb = e.getValue().stream().mapToDouble(ResourceMetric::getMemoryUsageMb).average().orElse(0.0);
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("date", e.getKey());
            pt.put("cpuPercent", round(cpu, 1));
            pt.put("memoryPercent", round(memPct, 1));
            pt.put("memoryUsageMb", round(memMb, 1));
            return pt;
        }).toList();

        // Application-wise carbon comparison
        Map<String, double[]> appCarbon = new LinkedHashMap<>();
        for (ApplicationEntity app : apps) {
            appCarbon.put(app.getName(), new double[2]);
        }
        for (CarbonEstimate ce : carbonEstimates) {
            if (ce.getApplication() != null) {
                double[] pair = appCarbon.computeIfAbsent(ce.getApplication().getName(), k -> new double[2]);
                pair[0] += ce.getElectricityKwh();
                pair[1] += ce.getCarbonEmissionsGco2e();
            }
        }
        List<Map<String, Object>> appComparison = appCarbon.entrySet().stream().map(e -> {
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("application", e.getKey());
            pt.put("energyKwh", round(e.getValue()[0], 4));
            pt.put("carbonGco2e", round(e.getValue()[1], 2));
            return pt;
        }).toList();

        // Before-and-after optimization comparison
        List<Map<String, Object>> beforeAfter = actions.stream().map(a -> {
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("optimization", a.getRecommendation().getAffectedResource());
            pt.put("category", a.getActionType());
            pt.put("beforeCarbonGco2e", round(a.getBeforeCarbonGco2e(), 2));
            pt.put("afterCarbonGco2e", round(a.getAfterCarbonGco2e(), 2));
            pt.put("estimatedAvoidedGco2e", round(a.getEstimatedAvoidedGco2e(), 2));
            pt.put("workloadNormalizationFactor", a.getWorkloadNormalizationFactor());
            pt.put("executedAt", a.getExecutedAt());
            return pt;
        }).toList();

        // Carbon intensity catalog for analytics
        List<Map<String, Object>> intensityTrends = intensityRepo.findAllByOrderByRecordedAtDesc().stream().map(ci -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("regionCode", ci.getRegionCode());
            m.put("regionName", ci.getRegionName());
            m.put("intensityGco2PerKwh", ci.getIntensityGco2PerKwh());
            m.put("renewablePercent", ci.getRenewablePercent());
            m.put("windowLabel", ci.getWindowLabel());
            m.put("lowCarbonWindow", ci.isLowCarbonWindow());
            return m;
        }).toList();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("kpis", kpis);
        payload.put("dailySeries", dailySeries);
        payload.put("monthlyTrend", monthlyTrend);
        payload.put("resourceTrend", resourceTrend);
        payload.put("applicationCarbonComparison", appComparison);
        payload.put("beforeAfterOptimization", beforeAfter);
        payload.put("carbonIntensityTrends", intensityTrends);
        payload.put("dataTransparencyNote", "CPU, memory, and runtime are measured telemetry (or explicitly tagged LOCAL_DEV_MODE when integrations are offline). Electricity (kWh), carbon emissions (gCO2e), and avoided emissions are model-derived estimates using methodology " + carbonService.getActiveMethodology().getVersion() + ".");
        return payload;
    }

    private double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
