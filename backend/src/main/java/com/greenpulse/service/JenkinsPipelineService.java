package com.greenpulse.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.greenpulse.config.GreenPulseProperties;
import com.greenpulse.dto.CarbonDtos.CarbonCalculationRequest;
import com.greenpulse.dto.CarbonDtos.CarbonCalculationResponse;
import com.greenpulse.model.*;
import com.greenpulse.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class JenkinsPipelineService {

    public static final List<String> STANDARD_10_STAGES = List.of(
            "Source Code Checkout",
            "Dependency Installation",
            "Compilation",
            "Unit Testing",
            "Code Quality Analysis",
            "Docker Image Creation",
            "Image Vulnerability Scanning",
            "Terraform Infrastructure Provisioning",
            "Application Deployment",
            "Post-Deployment Verification"
    );

    private final JenkinsBuildRepository buildRepo;
    private final PipelineStageRepository stageRepo;
    private final ApplicationRepository appRepo;
    private final RepoEntityRepository repoEntityRepo;
    private final IntegrationConfigRepository integrationRepo;
    private final CarbonCalculationService carbonService;
    private final SlackNotificationService slackService;
    private final AuditLogService auditLogService;
    private final GreenPulseProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final ExecutorService simulationExecutor = Executors.newCachedThreadPool();
    private final ConcurrentHashMap<Long, AtomicBoolean> abortFlags = new ConcurrentHashMap<>();
    private volatile String runtimeApiToken;
    private volatile String runtimeUsername;
    private static final DateTimeFormatter LOG_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC);

    public JenkinsPipelineService(JenkinsBuildRepository buildRepo,
                                  PipelineStageRepository stageRepo,
                                  ApplicationRepository appRepo,
                                  RepoEntityRepository repoEntityRepo,
                                  IntegrationConfigRepository integrationRepo,
                                  CarbonCalculationService carbonService,
                                  SlackNotificationService slackService,
                                  AuditLogService auditLogService,
                                  GreenPulseProperties properties,
                                  RestClient restClient,
                                  ObjectMapper objectMapper) {
        this.buildRepo = buildRepo;
        this.stageRepo = stageRepo;
        this.appRepo = appRepo;
        this.repoEntityRepo = repoEntityRepo;
        this.integrationRepo = integrationRepo;
        this.carbonService = carbonService;
        this.slackService = slackService;
        this.auditLogService = auditLogService;
        this.properties = properties;
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public void configureRuntimeCredentials(String username, String apiToken) {
        if (username != null && !username.isBlank()) {
            this.runtimeUsername = username.trim();
        }
        if (apiToken != null && !apiToken.isBlank()) {
            this.runtimeApiToken = apiToken.trim();
            integrationRepo.findByIntegrationKey("JENKINS").ifPresent(cfg -> {
                cfg.setSecretConfigured(true);
                if (this.runtimeUsername != null) cfg.setUsername(this.runtimeUsername);
                integrationRepo.save(cfg);
            });
        }
    }

    public Map<String, Object> checkConnectionStatus() {
        String url = resolveJenkinsUrl();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("endpoint", url);
        try {
            var req = restClient.get().uri(url + "/api/json?tree=mode,nodeDescription,jobs[name]");
            String authHeader = buildBasicAuthHeader();
            if (authHeader != null) {
                req.header("Authorization", authHeader);
            }
            var response = req.retrieve().toEntity(String.class);
            String jenkinsVersion = response.getHeaders().getFirst("X-Jenkins");
            JsonNode json = objectMapper.readTree(response.getBody());
            status.put("connected", true);
            status.put("reachable", true);
            status.put("authRequired", false);
            status.put("mode", "LIVE_JENKINS_API");
            status.put("jenkinsVersion", jenkinsVersion != null ? jenkinsVersion : "Detected");
            status.put("jobCount", json.path("jobs").size());
            status.put("message", "Connected to live Jenkins" + (jenkinsVersion != null ? " " + jenkinsVersion : "") + " at " + url + ".");
            updateIntegrationConfig("CONNECTED", "LIVE", null);
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            int code = ex.getStatusCode().value();
            String jenkinsVersion = ex.getResponseHeaders() != null ? ex.getResponseHeaders().getFirst("X-Jenkins") : null;
            if (code == 401 || code == 403) {
                String msg = "Jenkins" + (jenkinsVersion != null ? " " + jenkinsVersion : "")
                        + " is running at " + url + ", but requires a Jenkins Username & API Token in Settings → Integrations.";
                status.put("connected", false);
                status.put("reachable", true);
                status.put("authRequired", true);
                status.put("jenkinsVersion", jenkinsVersion != null ? jenkinsVersion : "Detected");
                status.put("mode", "AUTH_REQUIRED");
                status.put("message", msg);
                updateIntegrationConfig("AUTH_REQUIRED", "LOCAL_DEV_MODE", msg);
            } else {
                String msg = "Jenkins at " + url + " returned HTTP " + code + ". Running in LOCAL_DEV_MODE.";
                status.put("connected", false);
                status.put("reachable", false);
                status.put("mode", "LOCAL_DEV_MODE");
                status.put("message", msg);
                updateIntegrationConfig("DISCONNECTED", "LOCAL_DEV_MODE", msg);
            }
        } catch (Exception ex) {
            String msg = "No Jenkins server detected at " + url + ". Using interactive Jenkins Build Simulator (LOCAL_DEV_MODE).";
            status.put("connected", false);
            status.put("reachable", false);
            status.put("mode", "LOCAL_DEV_MODE");
            status.put("message", msg);
            updateIntegrationConfig("DISCONNECTED", "LOCAL_DEV_MODE", msg);
        }
        return status;
    }

    @Transactional
    public Map<String, Object> syncFromJenkins() {
        String url = resolveJenkinsUrl();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("endpoint", url);
        try {
            var req = restClient.get().uri(url + "/api/json?tree=jobs[name,lastBuild[number,result,duration,timestamp,url]]");
            String authHeader = buildBasicAuthHeader();
            if (authHeader != null) req.header("Authorization", authHeader);
            String body = req.retrieve().body(String.class);
            JsonNode root = objectMapper.readTree(body);
            int imported = 0;

            ApplicationEntity defaultApp = appRepo.findAll().stream().findFirst().orElse(null);
            if (defaultApp == null) {
                result.put("connected", true);
                result.put("importedCount", 0);
                result.put("message", "Jenkins connected, but no application registered in GREENPULSE yet.");
                return result;
            }

            for (JsonNode job : root.path("jobs")) {
                String jobName = job.path("name").asText();
                JsonNode lastBuild = job.path("lastBuild");
                if (lastBuild.isMissingNode() || lastBuild.isNull()) continue;
                int buildNum = lastBuild.path("number").asInt(0);
                if (buildNum <= 0 || buildRepo.findByJobNameAndBuildNumber(jobName, buildNum).isPresent()) continue;

                long durationSec = Math.max(10L, lastBuild.path("duration").asLong(60000L) / 1000L);
                long ts = lastBuild.path("timestamp").asLong(Instant.now().toEpochMilli());
                String buildStatus = lastBuild.path("result").asText("SUCCESS");

                recordBuildWithStages(defaultApp.getId(), jobName, buildNum, "main",
                        UUID.randomUUID().toString().substring(0, 8), "jenkins-sync", buildStatus,
                        durationSec, 58.0, 1450.0, 2.0, 4.0, true, "LIVE_JENKINS_API", Instant.ofEpochMilli(ts), null);
                imported++;
            }

            updateIntegrationConfig("CONNECTED", "LIVE", null);
            result.put("connected", true);
            result.put("mode", "LIVE_JENKINS_API");
            result.put("importedCount", imported);
            result.put("message", "Synced " + imported + " new build(s) from Jenkins API.");
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            String msg = (ex.getStatusCode().value() == 401 || ex.getStatusCode().value() == 403)
                    ? "Jenkins at " + url + " requires a Username & API Token. Configure it in Settings → Integrations."
                    : "Jenkins returned HTTP " + ex.getStatusCode().value() + " at " + url + ".";
            updateIntegrationConfig("AUTH_REQUIRED", "LOCAL_DEV_MODE", msg);
            result.put("connected", false);
            result.put("mode", "AUTH_REQUIRED");
            result.put("importedCount", 0);
            result.put("message", msg);
        } catch (Exception ex) {
            String msg = "No Jenkins server reachable at " + url + ". Showing database build history (LOCAL_DEV_MODE).";
            updateIntegrationConfig("DISCONNECTED", "LOCAL_DEV_MODE", msg);
            result.put("connected", false);
            result.put("mode", "LOCAL_DEV_MODE");
            result.put("importedCount", 0);
            result.put("message", msg);
        }
        return result;
    }

    /**
     * Ingests a Jenkins build (from real Jenkinsfile webhook or manual pipeline execution trigger),
     * persists all 10 pipeline stages, calculates energy & carbon via CarbonCalculationService,
     * and dispatches Slack notification.
     */
    @Transactional
    public JenkinsBuild recordBuildWithStages(Long applicationId,
                                              String jobName,
                                              Integer buildNumber,
                                              String branch,
                                              String commitHash,
                                              String triggeredBy,
                                              String status,
                                              long durationSeconds,
                                              double avgCpuPercent,
                                              double avgMemoryMb,
                                              double allocatedVcpus,
                                              double allocatedMemoryGb,
                                              boolean cachedDependenciesUsed,
                                              String dataSource,
                                              Instant startedAt,
                                              List<Map<String, Object>> customStages) {
        ApplicationEntity app = appRepo.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found: " + applicationId));

        RepositoryEntity repo = repoEntityRepo.findByApplicationId(applicationId).stream().findFirst().orElse(null);

        int nextNumber = buildNumber != null && buildNumber > 0
                ? buildNumber
                : buildRepo.findByApplicationIdOrderByStartedAtDesc(applicationId).stream()
                .mapToInt(JenkinsBuild::getBuildNumber).max().orElse(100) + 1;

        Instant start = startedAt != null ? startedAt : Instant.now().minusSeconds(durationSeconds);
        Instant end = start.plusSeconds(durationSeconds);

        CarbonCalculationResponse calc = carbonService.calculateAndPersist(new CarbonCalculationRequest(
                app.getId(),
                "JENKINS_BUILD",
                null,
                avgCpuPercent,
                allocatedVcpus,
                allocatedMemoryGb,
                durationSeconds,
                null,
                null,
                null
        ));

        JenkinsBuild build = new JenkinsBuild();
        build.setApplication(app);
        build.setRepository(repo);
        build.setJobName(jobName != null && !jobName.isBlank() ? jobName : app.getCode() + "-ci-cd");
        build.setBuildNumber(nextNumber);
        build.setBranch(branch != null && !branch.isBlank() ? branch : "main");
        build.setCommitHash(commitHash != null && !commitHash.isBlank() ? commitHash : UUID.randomUUID().toString().substring(0, 8));
        build.setTriggeredBy(triggeredBy != null && !triggeredBy.isBlank() ? triggeredBy : "jenkins");
        build.setStatus(status != null && !status.isBlank() ? status.toUpperCase() : "SUCCESS");
        build.setDataSource(dataSource != null ? dataSource : "WEBHOOK");
        build.setStartedAt(start);
        build.setCompletedAt(end);
        build.setDurationSeconds(durationSeconds);
        build.setAvgCpuPercent(avgCpuPercent);
        build.setAvgMemoryMb(avgMemoryMb);
        build.setAllocatedVcpus(allocatedVcpus);
        build.setAllocatedMemoryGb(allocatedMemoryGb);
        build.setEstimatedEnergyKwh(calc.estimatedElectricityKwh());
        build.setEstimatedCarbonGco2e(calc.estimatedCarbonGco2e());
        build.setCachedDependenciesUsed(cachedDependenciesUsed);
        build.setLogExcerpt("Pipeline completed with status " + build.getStatus()
                + " | Methodology " + calc.methodologyVersion()
                + " | Est. Energy: " + calc.estimatedElectricityKwh() + " kWh"
                + " | Est. Carbon: " + calc.estimatedCarbonGco2e() + " gCO2e");

        build = buildRepo.save(build);

        // Populate all 10 pipeline stages proportionally or from customStages payload
        double[] weights = {0.04, 0.16, 0.14, 0.18, 0.10, 0.15, 0.08, 0.06, 0.06, 0.03};
        if (!cachedDependenciesUsed) {
            weights = new double[]{0.03, 0.28, 0.13, 0.16, 0.09, 0.13, 0.07, 0.05, 0.04, 0.02};
        }

        Instant cursor = start;
        for (int i = 0; i < STANDARD_10_STAGES.size(); i++) {
            String stageName = STANDARD_10_STAGES.get(i);
            long stageDur = Math.max(2L, Math.round(durationSeconds * weights[i]));
            String stageStatus = "SUCCESS";
            if ("FAILURE".equalsIgnoreCase(build.getStatus()) && i == 3) {
                stageStatus = "FAILURE";
            } else if ("FAILURE".equalsIgnoreCase(build.getStatus()) && i > 3) {
                stageStatus = "SKIPPED";
                stageDur = 0L;
            }
            if (customStages != null && i < customStages.size()) {
                Map<String, Object> cs = customStages.get(i);
                if (cs.get("stageName") != null) stageName = String.valueOf(cs.get("stageName"));
                if (cs.get("status") != null) stageStatus = String.valueOf(cs.get("status"));
                if (cs.get("durationSeconds") instanceof Number n) stageDur = n.longValue();
            }

            double stageCpu = stageDur == 0 ? 0.0 : Math.min(98.0, avgCpuPercent * (0.85 + (i % 3) * 0.12));
            double stageMem = stageDur == 0 ? 0.0 : avgMemoryMb * (0.8 + (i % 4) * 0.08);
            double stageEnergy = stageDur == 0 ? 0.0 : carbonService.estimateEnergyOnly(stageCpu, allocatedVcpus, allocatedMemoryGb, stageDur);
            double stageCarbon = stageDur == 0 ? 0.0 : carbonService.estimateCarbonOnly(stageCpu, allocatedVcpus, allocatedMemoryGb, stageDur, null);

            PipelineStage ps = new PipelineStage();
            ps.setBuild(build);
            ps.setStageOrder(i + 1);
            ps.setStageName(stageName);
            ps.setStatus(stageStatus);
            ps.setDurationSeconds(stageDur);
            ps.setCpuPercent(Math.round(stageCpu * 10.0) / 10.0);
            ps.setMemoryMb(Math.round(stageMem * 10.0) / 10.0);
            ps.setEstimatedEnergyKwh(stageEnergy);
            ps.setEstimatedCarbonGco2e(stageCarbon);
            ps.setStartedAt(cursor);
            ps.setCompletedAt(cursor.plusSeconds(stageDur));
            cursor = cursor.plusSeconds(stageDur);
            stageRepo.save(ps);
        }

        // Dispatch Slack notification for build result or high carbon
        boolean isFailure = !"SUCCESS".equalsIgnoreCase(build.getStatus());
        slackService.sendNotification(
                isFailure ? "JENKINS_BUILD_FAILURE" : "JENKINS_BUILD_SUCCESS",
                "GREENPULSE PIPELINE " + build.getStatus() + ": " + build.getJobName() + " #" + build.getBuildNumber(),
                String.format("Application: %s\nBranch: %s (commit %s)\nDuration: %ds\nEstimated Energy: %.5f kWh\nEstimated Carbon: %.2f gCO2e (%s)",
                        app.getName(), build.getBranch(), build.getCommitHash(), build.getDurationSeconds(),
                        build.getEstimatedEnergyKwh(), build.getEstimatedCarbonGco2e(), calc.methodologyVersion()),
                isFailure ? "HIGH" : (build.getEstimatedCarbonGco2e() > 5.0 ? "WARNING" : "INFO")
        );

        auditLogService.log("JENKINS_BUILD_RECORDED", "JENKINS_BUILD", String.valueOf(build.getId()),
                build.getJobName() + " #" + build.getBuildNumber() + " (" + build.getStatus() + ") - " + build.getEstimatedCarbonGco2e() + " gCO2e");
        return build;
    }

    /**
     * Starts an asynchronous, real-time Jenkins-style 10-stage pipeline simulation
     * that progresses stage-by-stage in the database with live console output,
     * conditional Terraform execution, abort support, and real carbon calculations.
     */
    public Map<String, Object> startLiveSimulatedBuild(Long applicationId,
                                                       String branch,
                                                       String targetEnv,
                                                       boolean cachedDependenciesUsed,
                                                       boolean infraChanged,
                                                       Integer failAtStageOrder,
                                                       String triggeredBy) {
        ApplicationEntity app = appRepo.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found: " + applicationId));
        RepositoryEntity repo = repoEntityRepo.findByApplicationId(applicationId).stream().findFirst().orElse(null);

        int nextNumber = buildRepo.findByApplicationIdOrderByStartedAtDesc(applicationId).stream()
                .mapToInt(JenkinsBuild::getBuildNumber).max().orElse(100) + 1;

        String effectiveBranch = (branch != null && !branch.isBlank()) ? branch.trim() : "main";
        String effectiveEnv = (targetEnv != null && !targetEnv.isBlank()) ? targetEnv.trim().toLowerCase() : "dev";
        String commit = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String jobName = app.getCode() + "-pipeline";
        String repoUrl = repo != null ? repo.getGitUrl() : "https://github.com/greenpulse-org/" + app.getCode() + ".git";

        StringBuilder initLog = new StringBuilder();
        initLog.append(logLine("Started by user " + triggeredBy));
        initLog.append(logLine("Parameters: BRANCH=" + effectiveBranch + " TARGET_ENV=" + effectiveEnv
                + " CACHED_DEPS=" + cachedDependenciesUsed + " INFRA_CHANGED=" + infraChanged));
        initLog.append(logLine("Obtained Jenkinsfile from git " + repoUrl));
        initLog.append(logLine("[Pipeline] Start of Pipeline (Mode: JENKINS_SIMULATION)"));
        initLog.append(logLine("[Pipeline] node (Running on greenpulse-agent-01 in /var/jenkins_home/workspace/" + jobName + ")"));

        JenkinsBuild build = new JenkinsBuild();
        build.setApplication(app);
        build.setRepository(repo);
        build.setJobName(jobName);
        build.setBuildNumber(nextNumber);
        build.setBranch(effectiveBranch);
        build.setCommitHash(commit);
        build.setTriggeredBy(triggeredBy);
        build.setStatus("RUNNING");
        build.setDataSource("JENKINS_SIMULATION");
        build.setStartedAt(Instant.now());
        build.setDurationSeconds(0L);
        build.setAvgCpuPercent(0.0);
        build.setAvgMemoryMb(0.0);
        build.setAllocatedVcpus(2.0);
        build.setAllocatedMemoryGb(4.0);
        build.setEstimatedEnergyKwh(0.0);
        build.setEstimatedCarbonGco2e(0.0);
        build.setCachedDependenciesUsed(cachedDependenciesUsed);
        build.setLogExcerpt(initLog.toString());
        build = buildRepo.save(build);

        List<PipelineStage> createdStages = new ArrayList<>();
        for (int i = 0; i < STANDARD_10_STAGES.size(); i++) {
            PipelineStage ps = new PipelineStage();
            ps.setBuild(build);
            ps.setStageOrder(i + 1);
            ps.setStageName(STANDARD_10_STAGES.get(i));
            ps.setStatus("QUEUED");
            ps.setDurationSeconds(0L);
            ps.setCpuPercent(0.0);
            ps.setMemoryMb(0.0);
            ps.setEstimatedEnergyKwh(0.0);
            ps.setEstimatedCarbonGco2e(0.0);
            createdStages.add(stageRepo.save(ps));
        }

        final Long buildId = build.getId();
        AtomicBoolean aborted = new AtomicBoolean(false);
        abortFlags.put(buildId, aborted);

        auditLogService.log("JENKINS_SIMULATION_STARTED", "JENKINS_BUILD", String.valueOf(buildId),
                "Started Jenkins-style live simulation " + jobName + " #" + nextNumber + " (" + effectiveBranch + " -> " + effectiveEnv + ")");

        simulationExecutor.submit(() -> executeSimulatedStages(
                buildId, app.getId(), app.getName(), jobName, nextNumber, effectiveBranch, commit,
                effectiveEnv, cachedDependenciesUsed, infraChanged, failAtStageOrder, aborted));

        return toBuildMap(build, createdStages);
    }

    public Map<String, Object> abortBuild(Long buildId, String actor) {
        JenkinsBuild build = buildRepo.findById(buildId)
                .orElseThrow(() -> new IllegalArgumentException("Build not found: " + buildId));
        AtomicBoolean flag = abortFlags.get(buildId);
        if (flag != null) {
            flag.set(true);
        }
        if ("RUNNING".equalsIgnoreCase(build.getStatus())) {
            build.setStatus("ABORTED");
            build.setCompletedAt(Instant.now());
            build.setLogExcerpt((build.getLogExcerpt() != null ? build.getLogExcerpt() : "")
                    + logLine("Aborted by " + actor)
                    + logLine("Finished: ABORTED"));
            buildRepo.save(build);
            for (PipelineStage s : stageRepo.findByBuildIdOrderByStageOrderAsc(buildId)) {
                if ("QUEUED".equals(s.getStatus()) || "RUNNING".equals(s.getStatus())) {
                    s.setStatus("ABORTED");
                    s.setCompletedAt(Instant.now());
                    stageRepo.save(s);
                }
            }
            auditLogService.log("JENKINS_BUILD_ABORTED", "JENKINS_BUILD", String.valueOf(buildId),
                    "Aborted build " + build.getJobName() + " #" + build.getBuildNumber() + " by " + actor);
        }
        return getBuildDetails(buildId);
    }

    private void executeSimulatedStages(Long buildId,
                                        Long appId,
                                        String appName,
                                        String jobName,
                                        int buildNumber,
                                        String branch,
                                        String commit,
                                        String targetEnv,
                                        boolean cachedDeps,
                                        boolean infraChanged,
                                        Integer failAtStageOrder,
                                        AtomicBoolean aborted) {
        long[] simStageDurations = cachedDeps
                ? new long[]{8, 16, 24, 32, 18, 28, 15, 14, 16, 9}
                : new long[]{8, 52, 24, 32, 18, 34, 15, 14, 16, 9};
        double[] stageCpus = {24.0, 48.0, 74.0, 68.0, 56.0, 79.0, 62.0, 35.0, 42.0, 22.0};
        double[] stageMems = {640.0, 1420.0, 1880.0, 1950.0, 1560.0, 2120.0, 1340.0, 920.0, 1180.0, 780.0};
        long[] visualMs = cachedDeps
                ? new long[]{1100, 1400, 1700, 1900, 1400, 1900, 1400, 1200, 1500, 1100}
                : new long[]{1100, 2600, 1700, 1900, 1400, 2200, 1400, 1200, 1500, 1100};

        long totalDuration = 0L;
        double totalEnergy = 0.0;
        double totalCarbon = 0.0;
        double cpuSum = 0.0;
        double memSum = 0.0;
        int executedCount = 0;
        boolean failed = false;

        try {
            List<PipelineStage> stages = stageRepo.findByBuildIdOrderByStageOrderAsc(buildId);
            for (int i = 0; i < stages.size(); i++) {
                PipelineStage stage = stages.get(i);
                int order = stage.getStageOrder();

                if (aborted.get()) {
                    return;
                }

                // Conditional Terraform skip when infrastructure did not change
                if (order == 8 && !infraChanged) {
                    stage.setStatus("SKIPPED");
                    stage.setDurationSeconds(0L);
                    stage.setStartedAt(Instant.now());
                    stage.setCompletedAt(Instant.now());
                    stageRepo.save(stage);
                    appendBuildLog(buildId,
                            logLine("[Pipeline] stage (" + stage.getStageName() + ")") +
                            logLine("Stage \"" + stage.getStageName() + "\" skipped due to when conditional (INFRA_CHANGED=false)"));
                    continue;
                }

                // Mark stage RUNNING
                stage.setStatus("RUNNING");
                stage.setStartedAt(Instant.now());
                stageRepo.save(stage);
                appendBuildLog(buildId,
                        logLine("[Pipeline] { (" + stage.getStageName() + ")") +
                        buildStageStartCommandLog(order, appName, branch, commit, targetEnv, cachedDeps));

                // Simulated execution delay (interruptible by abort)
                long sleepStep = 250L;
                long slept = 0L;
                while (slept < visualMs[i]) {
                    if (aborted.get()) return;
                    Thread.sleep(Math.min(sleepStep, visualMs[i] - slept));
                    slept += sleepStep;
                }
                if (aborted.get()) return;

                long stageDur = simStageDurations[i];
                double stageCpu = stageCpus[i];
                double stageMem = stageMems[i];
                double stageEnergy = carbonService.estimateEnergyOnly(stageCpu, 2.0, 4.0, stageDur);
                double stageCarbon = carbonService.estimateCarbonOnly(stageCpu, 2.0, 4.0, stageDur, null);

                totalDuration += stageDur;
                totalEnergy += stageEnergy;
                totalCarbon += stageCarbon;
                cpuSum += stageCpu;
                memSum += stageMem;
                executedCount++;

                stage.setDurationSeconds(stageDur);
                stage.setCpuPercent(stageCpu);
                stage.setMemoryMb(stageMem);
                stage.setEstimatedEnergyKwh(stageEnergy);
                stage.setEstimatedCarbonGco2e(stageCarbon);
                stage.setCompletedAt(Instant.now());

                if (failAtStageOrder != null && failAtStageOrder == order) {
                    stage.setStatus("FAILURE");
                    stageRepo.save(stage);
                    failed = true;

                    appendBuildLog(buildId,
                            buildStageFailureLog(order, appName) +
                            logLine(String.format("Stage telemetry: duration=%ds, cpu=%.1f%%, mem=%.0fMB, estEnergy=%.5f kWh, estCarbon=%.3f gCO2e",
                                    stageDur, stageCpu, stageMem, stageEnergy, stageCarbon)) +
                            logLine("[Pipeline] } // stage (" + stage.getStageName() + ") -> FAILURE"));

                    // Mark remaining stages SKIPPED
                    for (int j = i + 1; j < stages.size(); j++) {
                        PipelineStage rem = stages.get(j);
                        rem.setStatus("SKIPPED");
                        stageRepo.save(rem);
                    }
                    updateRunningBuildProgress(buildId, totalDuration, cpuSum / executedCount, memSum / executedCount, totalEnergy, totalCarbon);
                    break;
                }

                stage.setStatus("SUCCESS");
                stageRepo.save(stage);
                appendBuildLog(buildId,
                        buildStageSuccessLog(order, appName, buildNumber, targetEnv) +
                        logLine(String.format("Stage telemetry: duration=%ds, cpu=%.1f%%, mem=%.0fMB, estEnergy=%.5f kWh, estCarbon=%.3f gCO2e",
                                stageDur, stageCpu, stageMem, stageEnergy, stageCarbon)) +
                        logLine("[Pipeline] } // stage (" + stage.getStageName() + ") -> SUCCESS"));

                updateRunningBuildProgress(buildId, totalDuration, cpuSum / executedCount, memSum / executedCount, totalEnergy, totalCarbon);
            }

            if (aborted.get()) return;

            double finalCpu = executedCount > 0 ? Math.round((cpuSum / executedCount) * 10.0) / 10.0 : 0.0;
            double finalMem = executedCount > 0 ? Math.round((memSum / executedCount) * 10.0) / 10.0 : 0.0;
            CarbonCalculationResponse persistedCalc = carbonService.calculateAndPersist(new CarbonCalculationRequest(
                    appId,
                    "JENKINS_BUILD",
                    buildId,
                    finalCpu,
                    2.0,
                    4.0,
                    Math.max(1L, totalDuration),
                    null,
                    null,
                    null
            ));

            final String finalStatus = failed ? "FAILURE" : "SUCCESS";
            final long finalTotalDuration = totalDuration;
            buildRepo.findById(buildId).ifPresent(b -> {
                b.setStatus(finalStatus);
                b.setCompletedAt(Instant.now());
                b.setDurationSeconds(finalTotalDuration);
                b.setAvgCpuPercent(finalCpu);
                b.setAvgMemoryMb(finalMem);
                b.setEstimatedEnergyKwh(persistedCalc.estimatedElectricityKwh());
                b.setEstimatedCarbonGco2e(persistedCalc.estimatedCarbonGco2e());
                b.setLogExcerpt((b.getLogExcerpt() != null ? b.getLogExcerpt() : "")
                        + logLine("[Pipeline] End of Pipeline")
                        + logLine(String.format("GREENPULSE Carbon Summary [%s]: %.5f kWh | %.3f gCO2e",
                                persistedCalc.methodologyVersion(), persistedCalc.estimatedElectricityKwh(), persistedCalc.estimatedCarbonGco2e()))
                        + logLine("Finished: " + finalStatus));
                buildRepo.save(b);
            });

            slackService.sendNotification(
                    failed ? "JENKINS_BUILD_FAILURE" : "JENKINS_BUILD_SUCCESS",
                    "GREENPULSE PIPELINE " + finalStatus + ": " + jobName + " #" + buildNumber,
                    String.format("Application: %s\nBranch: %s (%s)\nEnvironment: %s\nDuration: %ds\nEst. Energy: %.5f kWh\nEst. Carbon: %.3f gCO2e",
                            appName, branch, commit, targetEnv, totalDuration,
                            persistedCalc.estimatedElectricityKwh(), persistedCalc.estimatedCarbonGco2e()),
                    failed ? "HIGH" : "INFO"
            );
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } finally {
            abortFlags.remove(buildId);
        }
    }

    private void appendBuildLog(Long buildId, String addition) {
        buildRepo.findById(buildId).ifPresent(b -> {
            String cur = b.getLogExcerpt() != null ? b.getLogExcerpt() : "";
            b.setLogExcerpt(cur + addition);
            buildRepo.save(b);
        });
    }

    private void updateRunningBuildProgress(Long buildId, long totalDuration, double avgCpu, double avgMem, double energy, double carbon) {
        buildRepo.findById(buildId).ifPresent(b -> {
            b.setDurationSeconds(totalDuration);
            b.setAvgCpuPercent(Math.round(avgCpu * 10.0) / 10.0);
            b.setAvgMemoryMb(Math.round(avgMem * 10.0) / 10.0);
            b.setEstimatedEnergyKwh(Math.round(energy * 100000.0) / 100000.0);
            b.setEstimatedCarbonGco2e(Math.round(carbon * 1000.0) / 1000.0);
            buildRepo.save(b);
        });
    }

    private String logLine(String text) {
        return "[" + LOG_TIME_FMT.format(Instant.now()) + "] " + text + "\n";
    }

    private String buildStageStartCommandLog(int order, String appName, String branch, String commit, String env, boolean cached) {
        return switch (order) {
            case 1 -> logLine("+ git checkout -f " + branch + " && git rev-parse --short HEAD -> " + commit);
            case 2 -> logLine(cached
                    ? "+ ./mvnw dependency:go-offline -B (Using warm ~/.m2 cache volume)"
                    : "+ ./mvnw dependency:resolve -U -B (Cold cache: downloading dependencies from Maven Central)");
            case 3 -> logLine("+ ./mvnw clean compile -B (Compiling Java 21 sources for " + appName + ")");
            case 4 -> logLine("+ ./mvnw test -B (Running JUnit 5 & Spring Boot MockMvc integration tests)");
            case 5 -> logLine("+ ./mvnw verify -DskipTests -B (Running static code quality & complexity checks)");
            case 6 -> logLine("+ docker build --target runtime -t greenpulse/" + appName.toLowerCase() + ":build .");
            case 7 -> logLine("+ trivy image --severity HIGH,CRITICAL --no-progress greenpulse/" + appName.toLowerCase() + ":build");
            case 8 -> logLine("+ terraform init -input=false && terraform plan -var=environment=" + env + " && terraform apply -auto-approve");
            case 9 -> logLine("+ docker compose up -d --no-build " + appName.toLowerCase() + " (Target env: " + env + ")");
            case 10 -> logLine("+ curl -fsS http://localhost:8081/actuator/health && POST /api/pipelines/webhook/jenkins");
            default -> "";
        };
    }

    private String buildStageSuccessLog(int order, String appName, int buildNum, String env) {
        return switch (order) {
            case 1 -> logLine("Checked out clean working tree for " + appName);
            case 2 -> logLine("Dependencies resolved cleanly.");
            case 3 -> logLine("BUILD SUCCESS — compiled all source files with javac release 21.");
            case 4 -> logLine("Tests run: 24, Failures: 0, Errors: 0, Skipped: 0 — 100% passing.");
            case 5 -> logLine("Quality Gate: PASSED (0 blocker issues, 0 critical smells).");
            case 6 -> logLine("Successfully tagged greenpulse/" + appName.toLowerCase() + ":" + buildNum + "-alpine (182 MB)");
            case 7 -> logLine("Trivy scan complete: 0 CRITICAL, 0 HIGH vulnerabilities found.");
            case 8 -> logLine("Apply complete! Resources: 1 changed, 0 destroyed in workspace '" + env + "'.");
            case 9 -> logLine("Container greenpulse-" + appName.toLowerCase() + " started and attached to greenpulse-net.");
            case 10 -> logLine("Health check HTTP 200 {\"status\":\"UP\"} — carbon telemetry ingested.");
            default -> "";
        };
    }

    private String buildStageFailureLog(int order, String appName) {
        return switch (order) {
            case 4 -> logLine("ERROR: Tests run: 24, Failures: 1 — CarbonBudgetThresholdTest expected <= 4.5 gCO2e/build")
                    + logLine("ERROR: script returned exit code 1");
            case 7 -> logLine("ERROR: Trivy detected 1 CRITICAL vulnerability (CVE-2026-4102) in base image layer")
                    + logLine("ERROR: Pipeline halted by container security gate");
            default -> logLine("ERROR: Stage failed with non-zero exit code during " + appName + " build.");
        };
    }

    public List<Map<String, Object>> listBuildsWithStages() {
        List<JenkinsBuild> builds = buildRepo.findAllByOrderByStartedAtDesc();
        List<Map<String, Object>> list = new ArrayList<>();
        for (JenkinsBuild b : builds) {
            list.add(toBuildMap(b, stageRepo.findByBuildIdOrderByStageOrderAsc(b.getId())));
        }
        return list;
    }

    public Map<String, Object> getBuildDetails(Long buildId) {
        JenkinsBuild b = buildRepo.findById(buildId)
                .orElseThrow(() -> new IllegalArgumentException("Build not found: " + buildId));
        return toBuildMap(b, stageRepo.findByBuildIdOrderByStageOrderAsc(b.getId()));
    }

    private Map<String, Object> toBuildMap(JenkinsBuild b, List<PipelineStage> stages) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", b.getId());
        map.put("applicationId", b.getApplication().getId());
        map.put("applicationName", b.getApplication().getName());
        map.put("repositoryName", b.getRepository() != null ? b.getRepository().getName() : b.getApplication().getCode());
        map.put("jobName", b.getJobName());
        map.put("buildNumber", b.getBuildNumber());
        map.put("branch", b.getBranch());
        map.put("commitHash", b.getCommitHash());
        map.put("triggeredBy", b.getTriggeredBy());
        map.put("status", b.getStatus());
        map.put("dataSource", b.getDataSource());
        map.put("startedAt", b.getStartedAt());
        map.put("completedAt", b.getCompletedAt());
        map.put("durationSeconds", b.getDurationSeconds());
        map.put("avgCpuPercent", b.getAvgCpuPercent());
        map.put("avgMemoryMb", b.getAvgMemoryMb());
        map.put("allocatedVcpus", b.getAllocatedVcpus());
        map.put("allocatedMemoryGb", b.getAllocatedMemoryGb());
        map.put("estimatedEnergyKwh", b.getEstimatedEnergyKwh());
        map.put("estimatedCarbonGco2e", b.getEstimatedCarbonGco2e());
        map.put("cachedDependenciesUsed", b.isCachedDependenciesUsed());
        map.put("logExcerpt", b.getLogExcerpt());
        map.put("stages", stages.stream().map(s -> {
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("id", s.getId());
            sm.put("stageOrder", s.getStageOrder());
            sm.put("stageName", s.getStageName());
            sm.put("status", s.getStatus());
            sm.put("durationSeconds", s.getDurationSeconds());
            sm.put("cpuPercent", s.getCpuPercent());
            sm.put("memoryMb", s.getMemoryMb());
            sm.put("estimatedEnergyKwh", s.getEstimatedEnergyKwh());
            sm.put("estimatedCarbonGco2e", s.getEstimatedCarbonGco2e());
            return sm;
        }).toList());
        return map;
    }

    private String resolveJenkinsUrl() {
        return integrationRepo.findByIntegrationKey("JENKINS")
                .map(IntegrationConfig::getEndpointUrl)
                .filter(u -> u != null && !u.isBlank())
                .orElse(properties.getIntegrations().getJenkins().getUrl());
    }

    private String buildBasicAuthHeader() {
        String user = runtimeUsername != null && !runtimeUsername.isBlank()
                ? runtimeUsername
                : integrationRepo.findByIntegrationKey("JENKINS")
                .map(IntegrationConfig::getUsername)
                .filter(u -> u != null && !u.isBlank())
                .orElse(properties.getIntegrations().getJenkins().getUsername());
        String token = runtimeApiToken != null && !runtimeApiToken.isBlank()
                ? runtimeApiToken
                : properties.getIntegrations().getJenkins().getApiToken();
        if (user == null || user.isBlank() || token == null || token.isBlank()) return null;
        String encoded = Base64.getEncoder().encodeToString((user + ":" + token).getBytes(StandardCharsets.UTF_8));
        return "Basic " + encoded;
    }

    private void updateIntegrationConfig(String status, String mode, String error) {
        integrationRepo.findByIntegrationKey("JENKINS").ifPresent(cfg -> {
            cfg.setConnectionStatus(status);
            cfg.setMode(mode);
            cfg.setLastCheckedAt(Instant.now());
            cfg.setLastError(error != null && error.length() > 240 ? error.substring(0, 240) : error);
            integrationRepo.save(cfg);
        });
    }
}
