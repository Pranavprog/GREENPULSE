package com.greenpulse.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.greenpulse.config.GreenPulseProperties;
import com.greenpulse.dto.CarbonDtos.CarbonCalculationRequest;
import com.greenpulse.model.*;
import com.greenpulse.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class DockerIntelligenceService {

    private final DockerContainerRepository containerRepo;
    private final ResourceMetricRepository metricRepo;
    private final ApplicationRepository applicationRepo;
    private final IntegrationConfigRepository integrationRepo;
    private final CarbonCalculationService carbonService;
    private final SlackNotificationService slackService;
    private final AuditLogService auditLogService;
    private final GreenPulseProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public DockerIntelligenceService(DockerContainerRepository containerRepo,
                                     ResourceMetricRepository metricRepo,
                                     ApplicationRepository applicationRepo,
                                     IntegrationConfigRepository integrationRepo,
                                     CarbonCalculationService carbonService,
                                     SlackNotificationService slackService,
                                     AuditLogService auditLogService,
                                     GreenPulseProperties properties,
                                     RestClient restClient,
                                     ObjectMapper objectMapper) {
        this.containerRepo = containerRepo;
        this.metricRepo = metricRepo;
        this.applicationRepo = applicationRepo;
        this.integrationRepo = integrationRepo;
        this.carbonService = carbonService;
        this.slackService = slackService;
        this.auditLogService = auditLogService;
        this.properties = properties;
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> checkConnectionStatus() {
        String host = resolveDockerHost();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("endpoint", host);
        // 1. Try Docker Engine HTTP API
        try {
            String versionJson = restClient.get()
                    .uri(host + "/version")
                    .retrieve()
                    .body(String.class);
            JsonNode node = objectMapper.readTree(versionJson);
            String version = node.path("Version").asText("unknown");
            status.put("connected", true);
            status.put("mode", "LIVE_DOCKER_API");
            status.put("engineVersion", version);
            status.put("message", "Connected to Docker Engine API v" + version + " at " + host + ".");
            updateIntegrationConfig("CONNECTED", "LIVE", null);
            return status;
        } catch (Exception ignored) {
            // Fall through to native local Docker CLI (works with Windows Docker Desktop named pipe without TCP 2375)
        }

        // 2. Try native local Docker CLI (Windows Docker Desktop named pipe / Unix socket)
        String cliVersion = queryDockerCliVersion();
        if (cliVersion != null) {
            status.put("connected", true);
            status.put("mode", "LIVE_DOCKER_CLI");
            status.put("engineVersion", cliVersion);
            status.put("message", "Connected to local Docker Desktop Engine v" + cliVersion + " via native Docker CLI.");
            updateIntegrationConfig("CONNECTED", "LIVE", null);
            return status;
        }

        String friendlyMsg = "Docker Desktop daemon is not currently running on this workstation. Start Docker Desktop and click Sync to load live containers, or inspect stored LOCAL_DEV_MODE containers below.";
        status.put("connected", false);
        status.put("mode", "LOCAL_DEV_MODE");
        status.put("message", friendlyMsg);
        updateIntegrationConfig("DISCONNECTED", "LOCAL_DEV_MODE", friendlyMsg);
        return status;
    }

    /**
     * Synchronizes real container telemetry from Docker Engine API.
     * If Docker Engine API is unreachable, does NOT pretend it succeeded; returns explicit LOCAL_DEV_MODE report.
     */
    @Transactional
    public Map<String, Object> syncFromDockerEngine() {
        String host = resolveDockerHost();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("endpoint", host);
        try {
            String listJson = restClient.get()
                    .uri(host + "/containers/json?all=true")
                    .retrieve()
                    .body(String.class);
            JsonNode containers = objectMapper.readTree(listJson);
            int synced = 0;

            for (JsonNode c : containers) {
                String fullId = c.path("Id").asText();
                String shortId = fullId.length() > 12 ? fullId.substring(0, 12) : fullId;
                String rawName = c.path("Names").isArray() && !c.path("Names").isEmpty()
                        ? c.path("Names").get(0).asText().replaceFirst("^/", "")
                        : shortId;
                String image = c.path("Image").asText("unknown");
                String state = c.path("State").asText("unknown").toUpperCase();
                long createdEpoch = c.path("Created").asLong(Instant.now().getEpochSecond());
                long uptime = "RUNNING".equals(state) ? Math.max(0, Instant.now().getEpochSecond() - createdEpoch) : 0;

                double cpuPct = 0.0;
                double memUsageMb = 0.0;
                double memLimitMb = 512.0;
                double netRxMb = 0.0;
                double netTxMb = 0.0;
                double blkReadMb = 0.0;
                double blkWriteMb = 0.0;
                double vcpus = 1.0;

                if ("RUNNING".equals(state)) {
                    try {
                        String statsJson = restClient.get()
                                .uri(host + "/containers/" + fullId + "/stats?stream=false")
                                .retrieve()
                                .body(String.class);
                        JsonNode stats = objectMapper.readTree(statsJson);
                        cpuPct = computeDockerCpuPercent(stats);
                        long memUsageBytes = stats.path("memory_stats").path("usage").asLong(0);
                        long memLimitBytes = stats.path("memory_stats").path("limit").asLong(536870912L);
                        memUsageMb = round(memUsageBytes / (1024.0 * 1024.0), 2);
                        memLimitMb = round(memLimitBytes / (1024.0 * 1024.0), 2);
                        vcpus = Math.max(1.0, stats.path("cpu_stats").path("online_cpus").asDouble(1.0));

                        JsonNode networks = stats.path("networks");
                        if (networks.isObject()) {
                            Iterator<JsonNode> it = networks.elements();
                            while (it.hasNext()) {
                                JsonNode n = it.next();
                                netRxMb += n.path("rx_bytes").asLong(0) / (1024.0 * 1024.0);
                                netTxMb += n.path("tx_bytes").asLong(0) / (1024.0 * 1024.0);
                            }
                        }
                        JsonNode blkEntries = stats.path("blkio_stats").path("io_service_bytes_recursive");
                        if (blkEntries.isArray()) {
                            for (JsonNode entry : blkEntries) {
                                String op = entry.path("op").asText("");
                                long val = entry.path("value").asLong(0);
                                if ("Read".equalsIgnoreCase(op)) blkReadMb += val / (1024.0 * 1024.0);
                                if ("Write".equalsIgnoreCase(op)) blkWriteMb += val / (1024.0 * 1024.0);
                            }
                        }
                    } catch (Exception ignored) {
                        // Container stats unavailable (e.g., paused container)
                    }
                }

                DockerContainer entity = containerRepo.findByContainerId(shortId).orElseGet(DockerContainer::new);
                entity.setContainerId(shortId);
                entity.setContainerName(rawName);
                entity.setImage(image);
                entity.setStatus(state);
                entity.setDataSource("LIVE_DOCKER_API");
                entity.setCpuUsagePercent(round(cpuPct, 2));
                entity.setAllocatedVcpus(vcpus);
                entity.setMemoryUsageMb(memUsageMb);
                entity.setMemoryLimitMb(memLimitMb);
                entity.setNetworkRxMb(round(netRxMb, 2));
                entity.setNetworkTxMb(round(netTxMb, 2));
                entity.setBlockReadMb(round(blkReadMb, 2));
                entity.setBlockWriteMb(round(blkWriteMb, 2));
                entity.setUptimeSeconds(uptime);
                boolean isProd = rawName.toLowerCase().contains("prod");
                entity.setProduction(isProd);
                entity.setEnvironmentType(isProd ? "PRODUCTION" : "DEVELOPMENT");
                entity.setLastSyncedAt(Instant.now());
                entity = containerRepo.save(entity);

                recordMetricAndEstimate(entity);
                synced++;
            }

            updateIntegrationConfig("CONNECTED", "LIVE", null);
            auditLogService.log("DOCKER_SYNC", "DOCKER_ENGINE", host, "Synced " + synced + " live containers from Docker Engine API");
            result.put("connected", true);
            result.put("mode", "LIVE_DOCKER_API");
            result.put("syncedCount", synced);
            result.put("message", "Successfully synced " + synced + " containers from Docker Engine API.");
        } catch (Exception ex) {
            // Try native local Docker CLI before falling back to LOCAL_DEV_MODE
            Integer cliSynced = trySyncViaDockerCli();
            if (cliSynced != null) {
                updateIntegrationConfig("CONNECTED", "LIVE", null);
                auditLogService.log("DOCKER_SYNC", "DOCKER_CLI", "local-daemon", "Synced " + cliSynced + " live containers via native Docker CLI");
                result.put("connected", true);
                result.put("mode", "LIVE_DOCKER_CLI");
                result.put("syncedCount", cliSynced);
                result.put("message", "Synced " + cliSynced + " live container(s) from Docker Desktop.");
                return result;
            }
            String friendly = "Docker Desktop is not running locally. Start Docker Desktop and try again — showing stored LOCAL_DEV_MODE containers.";
            updateIntegrationConfig("DISCONNECTED", "LOCAL_DEV_MODE", friendly);
            result.put("connected", false);
            result.put("mode", "LOCAL_DEV_MODE");
            result.put("syncedCount", 0);
            result.put("message", friendly);
        }
        return result;
    }

    public List<Map<String, Object>> listContainersWithIntelligence() {
        List<DockerContainer> containers = containerRepo.findAllByOrderByLastSyncedAtDesc();
        List<Map<String, Object>> enriched = new ArrayList<>();
        for (DockerContainer c : containers) {
            boolean isRunning = "RUNNING".equalsIgnoreCase(c.getStatus());
            double memUtil = isRunning ? round(c.getMemoryUtilizationPercent(), 1) : 0.0;
            List<String> findings = detectInefficiencies(c);
            double hourlyEnergyKwh = isRunning ? carbonService.estimateEnergyOnly(
                    c.getCpuUsagePercent(), c.getAllocatedVcpus(), c.getMemoryLimitMb() / 1024.0, 3600) : 0.0;
            double hourlyCarbonGco2e = isRunning ? carbonService.estimateCarbonOnly(
                    c.getCpuUsagePercent(), c.getAllocatedVcpus(), c.getMemoryLimitMb() / 1024.0, 3600, null) : 0.0;

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", c.getId());
            item.put("containerId", c.getContainerId());
            item.put("containerName", c.getContainerName());
            item.put("applicationId", c.getApplication() != null ? c.getApplication().getId() : null);
            item.put("applicationName", c.getApplication() != null ? c.getApplication().getName() : "Unassigned");
            item.put("image", c.getImage());
            item.put("environmentType", c.getEnvironmentType());
            item.put("status", c.getStatus());
            item.put("dataSource", c.getDataSource());
            item.put("cpuUsagePercent", c.getCpuUsagePercent());
            item.put("allocatedVcpus", c.getAllocatedVcpus());
            item.put("memoryUsageMb", c.getMemoryUsageMb());
            item.put("memoryLimitMb", c.getMemoryLimitMb());
            item.put("memoryUtilizationPercent", memUtil);
            item.put("networkRxMb", c.getNetworkRxMb());
            item.put("networkTxMb", c.getNetworkTxMb());
            item.put("blockReadMb", c.getBlockReadMb());
            item.put("blockWriteMb", c.getBlockWriteMb());
            item.put("uptimeSeconds", c.getUptimeSeconds());
            item.put("production", c.isProduction());
            item.put("lastSyncedAt", c.getLastSyncedAt());
            item.put("findings", findings);
            item.put("efficiencyStatus", findings.isEmpty() ? "OPTIMAL" : (findings.contains("EXCESSIVE_CPU") ? "CRITICAL" : "NEEDS_OPTIMIZATION"));
            item.put("estimatedHourlyEnergyKwh", hourlyEnergyKwh);
            item.put("estimatedHourlyCarbonGco2e", hourlyCarbonGco2e);
            item.put("recommendationSummary", buildContainerRecommendation(c, memUtil, findings));
            enriched.add(item);
        }
        return enriched;
    }

    public List<String> detectInefficiencies(DockerContainer c) {
        List<String> flags = new ArrayList<>();
        if (!"RUNNING".equalsIgnoreCase(c.getStatus())) {
            if (!c.isProduction() && "EXITED".equalsIgnoreCase(c.getStatus())) {
                flags.add("UNUSED_DEV_ENVIRONMENT");
            }
            return flags;
        }
        double memUtil = c.getMemoryUtilizationPercent();
        if (c.getCpuUsagePercent() < 3.0 && (c.getNetworkRxMb() + c.getNetworkTxMb()) < 10.0) {
            flags.add("IDLE_CONTAINER");
        }
        if (c.getMemoryLimitMb() >= 1024.0 && memUtil < 35.0) {
            flags.add("OVER_PROVISIONED_MEMORY");
        }
        if (c.getAllocatedVcpus() >= 2.0 && c.getCpuUsagePercent() < 20.0) {
            flags.add("OVER_PROVISIONED_CPU");
        }
        if (c.getCpuUsagePercent() >= 85.0) {
            flags.add("EXCESSIVE_CPU");
        }
        if (!c.isProduction() && "DEVELOPMENT".equalsIgnoreCase(c.getEnvironmentType()) && c.getUptimeSeconds() > 86400 * 3 && c.getCpuUsagePercent() < 5.0) {
            flags.add("UNUSED_DEV_ENVIRONMENT");
        }
        return flags;
    }

    /**
     * Controlled container action (right-size memory limit, stop non-prod container).
     * STRICT SAFEGUARD: Never terminates a production container without explicit authorization flag.
     */
    @Transactional
    public Map<String, Object> performContainerAction(Long id, String action, Double newMemoryLimitMb, boolean explicitProductionAuthorization, String actor) {
        DockerContainer container = containerRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Container not found: " + id));

        if ("STOP".equalsIgnoreCase(action) || "TERMINATE".equalsIgnoreCase(action)) {
            if (container.isProduction() && !explicitProductionAuthorization) {
                auditLogService.log("CONTAINER_ACTION_BLOCKED", "DOCKER_CONTAINER", container.getContainerId(),
                        "Blocked unauthorized stop/termination attempt on production container " + container.getContainerName(), "DENIED");
                throw new IllegalStateException("SAFEGUARD BLOCKED: GREENPULSE never automatically stops or terminates production containers ("
                        + container.getContainerName() + ") without explicit administrator authorization.");
            }
            container.setStatus("STOPPED");
            container.setCpuUsagePercent(0.0);
            container.setMemoryUsageMb(0.0);
            containerRepo.save(container);
            auditLogService.log("CONTAINER_STOPPED", "DOCKER_CONTAINER", container.getContainerId(),
                    "Stopped container " + container.getContainerName() + " by " + actor);
            return Map.of("status", "STOPPED", "containerName", container.getContainerName(), "mode", container.getDataSource());
        }

        if ("RIGHTSIZE_MEMORY".equalsIgnoreCase(action)) {
            if (newMemoryLimitMb == null || newMemoryLimitMb < 128) {
                throw new IllegalArgumentException("Valid memory limit (>= 128 MB) is required");
            }
            double oldLimit = container.getMemoryLimitMb();
            container.setMemoryLimitMb(newMemoryLimitMb);
            container.setLastSyncedAt(Instant.now());
            containerRepo.save(container);
            auditLogService.log("CONTAINER_MEMORY_RIGHTSIZED", "DOCKER_CONTAINER", container.getContainerId(),
                    String.format("Updated %s memory limit from %.0f MB to %.0f MB", container.getContainerName(), oldLimit, newMemoryLimitMb));
            return Map.of(
                    "status", "UPDATED",
                    "containerName", container.getContainerName(),
                    "previousMemoryLimitMb", oldLimit,
                    "newMemoryLimitMb", newMemoryLimitMb,
                    "mode", container.getDataSource()
            );
        }

        throw new IllegalArgumentException("Unsupported container action: " + action);
    }

    @Transactional
    public DockerContainer registerOrUpdateContainerMetric(DockerContainer container) {
        DockerContainer saved = containerRepo.save(container);
        recordMetricAndEstimate(saved);
        if (saved.getCpuUsagePercent() >= 85.0 || (saved.getMemoryLimitMb() >= 1024 && saved.getMemoryUtilizationPercent() < 30.0)) {
            slackService.sendNotification(
                    "DOCKER_THRESHOLD_ALERT",
                    "GREENPULSE ALERT: " + saved.getContainerName(),
                    String.format("Container: %s\nCurrent memory limit: %.0f MB (%.1f%% utilization)\nCPU usage: %.1f%%\nRecommendation: Review container resource allocation and workload performance.",
                            saved.getContainerName(), saved.getMemoryLimitMb(), saved.getMemoryUtilizationPercent(), saved.getCpuUsagePercent()),
                    saved.getCpuUsagePercent() >= 85.0 ? "HIGH" : "WARNING"
            );
        }
        return saved;
    }

    private void recordMetricAndEstimate(DockerContainer c) {
        ResourceMetric metric = new ResourceMetric();
        metric.setApplication(c.getApplication());
        metric.setContainer(c);
        metric.setMetricSource(c.getDataSource());
        metric.setCpuUtilizationPercent(c.getCpuUsagePercent());
        metric.setMemoryUsageMb(c.getMemoryUsageMb());
        metric.setMemoryLimitMb(c.getMemoryLimitMb());
        metric.setNetworkIoMb(round(c.getNetworkRxMb() + c.getNetworkTxMb(), 2));
        metric.setBlockIoMb(round(c.getBlockReadMb() + c.getBlockWriteMb(), 2));
        metric.setRuntimeSeconds(3600L);
        metric.setMeasuredAt(Instant.now());
        metricRepo.save(metric);

        if ("RUNNING".equalsIgnoreCase(c.getStatus())) {
            carbonService.calculateAndPersist(new CarbonCalculationRequest(
                    c.getApplication() != null ? c.getApplication().getId() : null,
                    "DOCKER_CONTAINER",
                    c.getId(),
                    c.getCpuUsagePercent(),
                    c.getAllocatedVcpus(),
                    c.getMemoryLimitMb() / 1024.0,
                    3600L,
                    null,
                    null,
                    null
            ));
        }
    }

    private String buildContainerRecommendation(DockerContainer c, double memUtil, List<String> findings) {
        if (findings.contains("OVER_PROVISIONED_MEMORY")) {
            double recommendedMb = Math.max(256.0, Math.ceil((c.getMemoryUsageMb() * 1.5) / 128.0) * 128.0);
            return String.format("Memory limit is %.0f MB with %.1f%% utilization. Consider reducing to %.0f MB after workload testing.",
                    c.getMemoryLimitMb(), memUtil, recommendedMb);
        }
        if (findings.contains("IDLE_CONTAINER") || findings.contains("UNUSED_DEV_ENVIRONMENT")) {
            return c.isProduction()
                    ? "Low utilization detected on production container. Verify standby requirement before adjusting."
                    : "Non-production container appears idle. Consider stopping or scheduling auto-shutdown outside work hours.";
        }
        if (findings.contains("EXCESSIVE_CPU")) {
            return "Sustained high CPU utilization (>=85%). Profile hot code paths or review horizontal scaling.";
        }
        if (findings.contains("OVER_PROVISIONED_CPU")) {
            return String.format("%.1f vCPUs allocated with %.1f%% usage. Review CPU quota allocation.", c.getAllocatedVcpus(), c.getCpuUsagePercent());
        }
        return "Resource allocation is aligned with measured workload.";
    }

    private double computeDockerCpuPercent(JsonNode stats) {
        long cpuDelta = stats.path("cpu_stats").path("cpu_usage").path("total_usage").asLong(0)
                - stats.path("precpu_stats").path("cpu_usage").path("total_usage").asLong(0);
        long systemDelta = stats.path("cpu_stats").path("system_cpu_usage").asLong(0)
                - stats.path("precpu_stats").path("system_cpu_usage").asLong(0);
        int onlineCpus = stats.path("cpu_stats").path("online_cpus").asInt(1);
        if (systemDelta > 0 && cpuDelta > 0) {
            return ((double) cpuDelta / (double) systemDelta) * onlineCpus * 100.0;
        }
        return 0.0;
    }

    private String resolveDockerHost() {
        return integrationRepo.findByIntegrationKey("DOCKER")
                .map(IntegrationConfig::getEndpointUrl)
                .filter(u -> u != null && !u.isBlank())
                .orElse(properties.getIntegrations().getDocker().getHost());
    }

    private void updateIntegrationConfig(String status, String mode, String error) {
        integrationRepo.findByIntegrationKey("DOCKER").ifPresent(cfg -> {
            cfg.setConnectionStatus(status);
            cfg.setMode(mode);
            cfg.setLastCheckedAt(Instant.now());
            cfg.setLastError(error != null && error.length() > 240 ? error.substring(0, 240) : error);
            integrationRepo.save(cfg);
        });
    }

    private String queryDockerCliVersion() {
        try {
            Process p = new ProcessBuilder("docker", "version", "--format", "{{.Server.Version}}")
                    .redirectErrorStream(true).start();
            boolean done = p.waitFor(3, TimeUnit.SECONDS);
            if (done && p.exitValue() == 0) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String out = br.readLine();
                    if (out != null && !out.isBlank() && !out.toLowerCase().contains("error") && !out.toLowerCase().contains("cannot")) {
                        return out.trim();
                    }
                }
            } else {
                p.destroyForcibly();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private Integer trySyncViaDockerCli() {
        if (queryDockerCliVersion() == null) return null;
        try {
            Process ps = new ProcessBuilder("docker", "ps", "-a", "--format", "{{json .}}")
                    .redirectErrorStream(true).start();
            List<String> psLines = new ArrayList<>();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(ps.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.trim().startsWith("{")) psLines.add(line.trim());
                }
            }
            if (!ps.waitFor(5, TimeUnit.SECONDS) || ps.exitValue() != 0) return null;

            Map<String, JsonNode> statsMap = new HashMap<>();
            Process st = new ProcessBuilder("docker", "stats", "--no-stream", "--format", "{{json .}}")
                    .redirectErrorStream(true).start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(st.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.trim().startsWith("{")) {
                        JsonNode n = objectMapper.readTree(line.trim());
                        statsMap.put(n.path("ID").asText(), n);
                    }
                }
            }
            st.waitFor(5, TimeUnit.SECONDS);

            int synced = 0;
            for (String line : psLines) {
                JsonNode c = objectMapper.readTree(line);
                String cid = c.path("ID").asText();
                String shortId = cid.length() > 12 ? cid.substring(0, 12) : cid;
                String name = c.path("Names").asText(shortId);
                String image = c.path("Image").asText("unknown");
                String state = c.path("State").asText("unknown").toUpperCase();

                double cpuPct = 0.0;
                double memUsageMb = 0.0;
                double memLimitMb = 512.0;

                JsonNode s = statsMap.get(cid);
                if (s != null) {
                    cpuPct = parseDoubleSafe(s.path("CPUPerc").asText("0").replace("%", ""), 0.0);
                    String memRaw = s.path("MemUsage").asText("");
                    if (memRaw.contains("/")) {
                        String[] parts = memRaw.split("/");
                        memUsageMb = parseSizeToMb(parts[0].trim());
                        memLimitMb = Math.max(128.0, parseSizeToMb(parts[1].trim()));
                    }
                }

                DockerContainer entity = containerRepo.findByContainerId(shortId).orElseGet(DockerContainer::new);
                entity.setContainerId(shortId);
                entity.setContainerName(name);
                entity.setImage(image);
                entity.setStatus(state);
                entity.setDataSource("LIVE_DOCKER_CLI");
                entity.setCpuUsagePercent(round(cpuPct, 2));
                entity.setAllocatedVcpus(1.0);
                entity.setMemoryUsageMb(round(memUsageMb, 2));
                entity.setMemoryLimitMb(round(memLimitMb, 2));
                entity.setUptimeSeconds("RUNNING".equals(state) ? 3600L : 0L);
                boolean isProd = name.toLowerCase().contains("prod");
                entity.setProduction(isProd);
                entity.setEnvironmentType(isProd ? "PRODUCTION" : "DEVELOPMENT");
                entity.setLastSyncedAt(Instant.now());
                entity = containerRepo.save(entity);
                recordMetricAndEstimate(entity);
                synced++;
            }
            return synced;
        } catch (Exception ignored) {
            return null;
        }
    }

    private double parseDoubleSafe(String s, double fallback) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return fallback; }
    }

    private double parseSizeToMb(String raw) {
        String upper = raw.toUpperCase().replace(" ", "");
        double val = parseDoubleSafe(upper.replaceAll("[^0-9.]", ""), 0.0);
        if (upper.endsWith("GIB") || upper.endsWith("GB")) return val * 1024.0;
        if (upper.endsWith("KIB") || upper.endsWith("KB")) return val / 1024.0;
        return val;
    }

    private double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
