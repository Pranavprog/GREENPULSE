package com.greenpulse.config;

import com.greenpulse.dto.CarbonDtos.CarbonCalculationRequest;
import com.greenpulse.model.*;
import com.greenpulse.repository.*;
import com.greenpulse.service.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Seeds initial users, applications, environments, LOCAL_DEV_MODE containers,
 * historical builds, releases, and runs the real CarbonCalculationService &
 * OptimizationEngineService on first startup so the platform is immediately
 * functional with genuine engine-computed database records.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepo;
    private final ApplicationRepository appRepo;
    private final RepoEntityRepository repoEntityRepo;
    private final InfrastructureEnvironmentRepository envRepo;
    private final DockerContainerRepository containerRepo;
    private final ResourceMetricRepository metricRepo;
    private final JenkinsBuildRepository buildRepo;
    private final ReleaseRecordRepository releaseRepo;
    private final PasswordEncoder passwordEncoder;
    private final CarbonCalculationService carbonService;
    private final JenkinsPipelineService pipelineService;
    private final DeploymentManagerService deploymentService;
    private final OptimizationEngineService optimizationService;
    private final ReleaseComparisonService comparisonService;
    private final CarbonEstimateRepository carbonEstimateRepo;
    private final IntegrationConfigRepository integrationRepo;

    public DataSeeder(UserRepository userRepo,
                      ApplicationRepository appRepo,
                      RepoEntityRepository repoEntityRepo,
                      InfrastructureEnvironmentRepository envRepo,
                      DockerContainerRepository containerRepo,
                      ResourceMetricRepository metricRepo,
                      JenkinsBuildRepository buildRepo,
                      ReleaseRecordRepository releaseRepo,
                      PasswordEncoder passwordEncoder,
                      CarbonCalculationService carbonService,
                      JenkinsPipelineService pipelineService,
                      DeploymentManagerService deploymentService,
                      OptimizationEngineService optimizationService,
                      ReleaseComparisonService comparisonService,
                      CarbonEstimateRepository carbonEstimateRepo,
                      IntegrationConfigRepository integrationRepo) {
        this.userRepo = userRepo;
        this.appRepo = appRepo;
        this.repoEntityRepo = repoEntityRepo;
        this.envRepo = envRepo;
        this.containerRepo = containerRepo;
        this.metricRepo = metricRepo;
        this.buildRepo = buildRepo;
        this.releaseRepo = releaseRepo;
        this.passwordEncoder = passwordEncoder;
        this.carbonService = carbonService;
        this.pipelineService = pipelineService;
        this.deploymentService = deploymentService;
        this.optimizationService = optimizationService;
        this.comparisonService = comparisonService;
        this.carbonEstimateRepo = carbonEstimateRepo;
        this.integrationRepo = integrationRepo;
    }

    @Override
    public void run(String... args) {
        seedUsers();
        integrationRepo.findByIntegrationKey("JENKINS").ifPresent(cfg -> {
            if ("http://localhost:8085".equals(cfg.getEndpointUrl())) {
                cfg.setEndpointUrl("http://localhost:8080");
                cfg.setLastError(null);
                integrationRepo.save(cfg);
            }
        });
        // Clear any stale raw exception messages from earlier runs
        integrationRepo.findAll().forEach(cfg -> {
            if (cfg.getLastError() != null && (cfg.getLastError().contains("getsockopt") || cfg.getLastError().contains("CreateProcess"))) {
                cfg.setLastError(null);
                integrationRepo.save(cfg);
            }
        });
        if (appRepo.count() > 0) {
            return;
        }
        seedDomainData();
    }

    private void seedUsers() {
        createUserIfAbsent("admin", "admin@greenpulse.io", "Pranav Kumar (Admin)", "Admin@123", Role.ADMINISTRATOR);
        createUserIfAbsent("devops", "devops@greenpulse.io", "Aarav Sharma (DevOps)", "Devops@123", Role.DEVOPS_ENGINEER);
        createUserIfAbsent("developer", "dev@greenpulse.io", "Maya Lin (Developer)", "Dev@1234", Role.DEVELOPER);
        createUserIfAbsent("analyst", "sustainability@greenpulse.io", "Elena Verde (Analyst)", "Green@123", Role.SUSTAINABILITY_ANALYST);
    }

    private void createUserIfAbsent(String username, String email, String fullName, String rawPassword, Role role) {
        if (userRepo.existsByUsername(username)) return;
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setFullName(fullName);
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setRole(role);
        u.setEnabled(true);
        userRepo.save(u);
    }

    private void seedDomainData() {
        ApplicationEntity studentSvc = saveApp("Student-Service", "student-service", "Core academic enrollment & student profile microservice.", "Platform Core", "Java 21, Spring Boot, MySQL", "HIGH");
        ApplicationEntity billingApi = saveApp("Billing-API", "billing-api", "Tuition invoicing, ledger reconciliation, and payment gateway API.", "FinTech Engineering", "Java 21, Spring Boot, Redis", "CRITICAL");
        ApplicationEntity analyticsWorker = saveApp("Analytics-Worker", "analytics-worker", "Asynchronous telemetry aggregator and sustainability reporting batch service.", "Data & GreenOps", "Java 21, Spring Batch", "STANDARD");
        ApplicationEntity portalWeb = saveApp("Campus-Portal-UI", "campus-portal-ui", "Student and faculty self-service React web portal.", "Web Experience", "React, TypeScript, Nginx", "STANDARD");

        saveRepo(studentSvc, "greenpulse/student-service", "https://github.com/greenpulse-org/student-service.git");
        saveRepo(billingApi, "greenpulse/billing-api", "https://github.com/greenpulse-org/billing-api.git");
        saveRepo(analyticsWorker, "greenpulse/analytics-worker", "https://github.com/greenpulse-org/analytics-worker.git");
        saveRepo(portalWeb, "greenpulse/campus-portal-ui", "https://github.com/greenpulse-org/campus-portal-ui.git");

        // Environments (DEV, TEST, STAGING, PROD)
        InfrastructureEnvironment devEnv = saveEnv(studentSvc, "student-service-dev", "DEVELOPMENT", "IN-SOUTH", "dev", "terraform/main.tf", 2.0, 4.0, 2, true);
        InfrastructureEnvironment testEnv = saveEnv(billingApi, "billing-api-test", "TESTING", "IN-SOUTH", "test", "terraform/main.tf", 2.0, 4.0, 2, true);
        InfrastructureEnvironment stageEnv = saveEnv(analyticsWorker, "analytics-worker-staging", "STAGING", "EU-CENTRAL", "staging", "terraform/main.tf", 2.0, 4.0, 1, true);
        InfrastructureEnvironment prodEnv = saveEnv(studentSvc, "student-service-prod", "PRODUCTION", "US-WEST", "prod", "terraform/main.tf", 4.0, 8.0, 2, false);
        InfrastructureEnvironment billingProd = saveEnv(billingApi, "billing-api-prod", "PRODUCTION", "EU-NORTH", "prod-eu", "terraform/main.tf", 4.0, 8.0, 2, false);

        // Docker Containers (tagged LOCAL_DEV_MODE until synced with live Docker Engine)
        DockerContainer c1 = saveContainer(studentSvc, "gp-cnt-01a9f", "Student-Service", "greenpulse/student-service:1.1.0", "PRODUCTION", "RUNNING", 28.4, 2.0, 512.0, 2048.0, 142.5, 98.3, 18.2, 7.4, 432000L, true);
        DockerContainer c2 = saveContainer(billingApi, "gp-cnt-02b8e", "Billing-API-Prod", "greenpulse/billing-api:2.3.0-alpine", "PRODUCTION", "RUNNING", 46.2, 2.0, 920.0, 1536.0, 310.4, 240.1, 45.0, 21.3, 604800L, true);
        DockerContainer c3 = saveContainer(analyticsWorker, "gp-cnt-03c7d", "Analytics-Worker-Dev", "greenpulse/analytics-worker:0.9.4", "DEVELOPMENT", "RUNNING", 1.8, 2.0, 240.0, 2048.0, 4.2, 1.8, 2.1, 0.5, 390000L, false);
        DockerContainer c4 = saveContainer(portalWeb, "gp-cnt-04d6c", "Campus-Portal-Staging", "greenpulse/campus-portal:1.4.2-alpine", "STAGING", "RUNNING", 14.5, 2.0, 195.0, 1024.0, 68.1, 52.0, 3.0, 1.2, 216000L, false);
        DockerContainer c5 = saveContainer(studentSvc, "gp-cnt-05e5b", "Student-Service-Sandbox", "greenpulse/student-service:1.0.9", "DEVELOPMENT", "RUNNING", 1.2, 1.0, 180.0, 1024.0, 1.5, 0.9, 0.8, 0.2, 518400L, false);
        DockerContainer c6 = saveContainer(analyticsWorker, "gp-cnt-06f4a", "Analytics-ETL-Batch", "greenpulse/etl-runner:1.2.0", "TESTING", "RUNNING", 88.5, 2.0, 1680.0, 2048.0, 420.0, 190.0, 310.5, 145.2, 86400L, false);

        // Historical resource metrics & carbon estimates spread over the last 7 days
        List<DockerContainer> allContainers = List.of(c1, c2, c3, c4, c5, c6);
        Instant now = Instant.now();
        for (int dayOffset = 6; dayOffset >= 0; dayOffset--) {
            Instant ts = now.minus(dayOffset, ChronoUnit.DAYS);
            for (DockerContainer c : allContainers) {
                double factor = 0.88 + ((dayOffset + c.getId()) % 4) * 0.08;
                ResourceMetric rm = new ResourceMetric();
                rm.setApplication(c.getApplication());
                rm.setContainer(c);
                rm.setMetricSource("LOCAL_DEV_MODE");
                rm.setCpuUtilizationPercent(Math.min(96.0, Math.round(c.getCpuUsagePercent() * factor * 10.0) / 10.0));
                rm.setMemoryUsageMb(Math.round(c.getMemoryUsageMb() * factor * 10.0) / 10.0);
                rm.setMemoryLimitMb(c.getMemoryLimitMb());
                rm.setNetworkIoMb(Math.round((c.getNetworkRxMb() + c.getNetworkTxMb()) * factor * 10.0) / 10.0);
                rm.setBlockIoMb(Math.round((c.getBlockReadMb() + c.getBlockWriteMb()) * factor * 10.0) / 10.0);
                rm.setRuntimeSeconds(3600L * 4);
                rm.setMeasuredAt(ts);
                metricRepo.save(rm);

                var calc = carbonService.calculateAndPersist(new CarbonCalculationRequest(
                        c.getApplication().getId(), "DOCKER_CONTAINER", c.getId(),
                        rm.getCpuUtilizationPercent(), c.getAllocatedVcpus(), c.getMemoryLimitMb() / 1024.0,
                        3600L * 4, "IN-SOUTH", null, true
                ));
                // Backdate timestamp for realistic time-series trend
                carbonEstimateRepo.findById(calc.carbonEstimateId()).ifPresent(ce -> {
                    ce.setEstimatedAt(ts);
                    carbonEstimateRepo.save(ce);
                });
            }
        }

        // Jenkins Builds (all 10 pipeline stages populated & calculated via CarbonCalculationService)
        pipelineService.recordBuildWithStages(studentSvc.getId(), "student-service-pipeline", 141, "feature/cache-tuning", "a91c4e2f", "developer", "SUCCESS", 310, 64.0, 1850.0, 2.0, 4.0, false, "LOCAL_DEV_MODE", now.minus(5, ChronoUnit.DAYS), null);
        pipelineService.recordBuildWithStages(studentSvc.getId(), "student-service-pipeline", 142, "feature/cache-tuning", "b72e19a1", "developer", "FAILURE", 145, 71.0, 1920.0, 2.0, 4.0, false, "LOCAL_DEV_MODE", now.minus(4, ChronoUnit.DAYS), null);
        pipelineService.recordBuildWithStages(studentSvc.getId(), "student-service-pipeline", 143, "main", "c83f05b4", "devops", "SUCCESS", 225, 58.0, 1420.0, 2.0, 4.0, true, "LOCAL_DEV_MODE", now.minus(2, ChronoUnit.DAYS), null);
        pipelineService.recordBuildWithStages(billingApi.getId(), "billing-api-pipeline", 88, "main", "d44a91c7", "devops", "SUCCESS", 260, 61.5, 1680.0, 2.0, 4.0, true, "LOCAL_DEV_MODE", now.minus(3, ChronoUnit.DAYS), null);
        pipelineService.recordBuildWithStages(analyticsWorker.getId(), "analytics-worker-pipeline", 52, "develop", "e55b82d9", "developer", "SUCCESS", 385, 74.0, 2450.0, 4.0, 8.0, false, "LOCAL_DEV_MODE", now.minus(1, ChronoUnit.DAYS), null);
        pipelineService.recordBuildWithStages(portalWeb.getId(), "campus-portal-ui-pipeline", 64, "main", "f66c73e0", "developer", "SUCCESS", 175, 48.0, 1120.0, 2.0, 4.0, true, "LOCAL_DEV_MODE", now.minus(6, ChronoUnit.HOURS), null);

        // Releases for Application & Release Comparison (v1.0 vs v1.1 efficient, plus v1.2 regression example)
        comparisonService.recordRelease(studentSvc.getId(), "v1.0.0", "901ab23c", 44.5, 1180.0, 148.0, 285.0, 0.35, 99.92, 295, 120.0);
        comparisonService.recordRelease(studentSvc.getId(), "v1.1.0", "c83f05b4", 29.0, 620.0, 118.0, 224.0, 0.21, 99.97, 225, 145.0);
        comparisonService.recordRelease(studentSvc.getId(), "v1.2.0-rc1", "f92de104", 18.0, 440.0, 245.0, 490.0, 2.40, 98.80, 210, 155.0);

        comparisonService.recordRelease(billingApi.getId(), "v2.2.0", "712cd89a", 41.0, 960.0, 92.0, 180.0, 0.12, 99.98, 240, 210.0);
        comparisonService.recordRelease(billingApi.getId(), "v2.3.0", "d44a91c7", 49.5, 1120.0, 96.0, 195.0, 0.14, 99.97, 260, 195.0);

        // Deployments
        deploymentService.createDeployment(studentSvc.getId(), devEnv.getId(), "v1.1.0", "greenpulse/student-service:1.1.0", "STANDARD", false, true, false, "Dev rollout with Terraform local Docker network.", "devops");
        deploymentService.createDeployment(billingApi.getId(), billingProd.getId(), "v2.3.0", "greenpulse/billing-api:2.3.0-alpine", "SECURITY_PATCH", true, false, false, "Critical TLS dependency patch — bypassed carbon window deferral.", "devops");
        deploymentService.createDeployment(studentSvc.getId(), prodEnv.getId(), "v1.1.0", "greenpulse/student-service:1.1.0", "RELEASE", false, true, false, "Production release awaiting approval gate.", "devops");
        deploymentService.createDeployment(analyticsWorker.getId(), stageEnv.getId(), "v0.9.4", "greenpulse/analytics-worker:0.9.4", "STANDARD", false, false, true, "Non-urgent staging refresh deferred to low-carbon window.", "developer");

        // Run the real Rule-Based Optimization Engine
        List<OptimizationRecommendation> generated = optimizationService.runOptimizationAnalysis("system-bootstrap");

        // Approve and execute 2 non-production recommendations so Before/After savings analytics have real executed outcomes
        int executed = 0;
        for (OptimizationRecommendation rec : generated) {
            if (!rec.isProductionResource() && executed < 2
                    && ("RULE-03-IDLE-DEV".equals(rec.getRuleCode()) || "RULE-09-NONPROD-SCALE".equals(rec.getRuleCode()) || "RULE-04-DEP-CACHE".equals(rec.getRuleCode()))) {
                optimizationService.approveRecommendation(rec.getId(), "admin");
                optimizationService.executeApprovedRecommendation(rec.getId(), "devops", false);
                executed++;
            }
        }
    }

    private ApplicationEntity saveApp(String name, String code, String desc, String team, String stack, String crit) {
        ApplicationEntity app = new ApplicationEntity();
        app.setName(name);
        app.setCode(code);
        app.setDescription(desc);
        app.setOwnerTeam(team);
        app.setTechStack(stack);
        app.setCriticality(crit);
        return appRepo.save(app);
    }

    private void saveRepo(ApplicationEntity app, String name, String url) {
        RepositoryEntity r = new RepositoryEntity();
        r.setApplication(app);
        r.setName(name);
        r.setGitUrl(url);
        r.setDefaultBranch("main");
        r.setProvider("GITHUB");
        repoEntityRepo.save(r);
    }

    private InfrastructureEnvironment saveEnv(ApplicationEntity app, String name, String type, String region, String ws, String path, double vcpus, double memGb, int replicas, boolean autoScale) {
        InfrastructureEnvironment e = new InfrastructureEnvironment();
        e.setApplication(app);
        e.setName(name);
        e.setEnvironmentType(type);
        e.setRegionCode(region);
        e.setTerraformWorkspace(ws);
        e.setTerraformConfigPath(path);
        e.setAllocatedVcpus(vcpus);
        e.setAllocatedMemoryGb(memGb);
        e.setContainerReplicas(replicas);
        e.setAutoScaleEligible(autoScale);
        e.setStatus("ACTIVE");
        e.setLastProvisionedAt(Instant.now().minus(2, ChronoUnit.DAYS));
        return envRepo.save(e);
    }

    private DockerContainer saveContainer(ApplicationEntity app, String cid, String name, String image, String envType, String status,
                                          double cpu, double vcpus, double memUsage, double memLimit,
                                          double rx, double tx, double br, double bw, long uptime, boolean prod) {
        DockerContainer c = new DockerContainer();
        c.setApplication(app);
        c.setContainerId(cid);
        c.setContainerName(name);
        c.setImage(image);
        c.setEnvironmentType(envType);
        c.setStatus(status);
        c.setDataSource("LOCAL_DEV_MODE");
        c.setCpuUsagePercent(cpu);
        c.setAllocatedVcpus(vcpus);
        c.setMemoryUsageMb(memUsage);
        c.setMemoryLimitMb(memLimit);
        c.setNetworkRxMb(rx);
        c.setNetworkTxMb(tx);
        c.setBlockReadMb(br);
        c.setBlockWriteMb(bw);
        c.setUptimeSeconds(uptime);
        c.setProduction(prod);
        c.setLastSyncedAt(Instant.now());
        return containerRepo.save(c);
    }
}
