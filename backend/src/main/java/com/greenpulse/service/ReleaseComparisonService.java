package com.greenpulse.service;

import com.greenpulse.model.ApplicationEntity;
import com.greenpulse.model.ReleaseRecord;
import com.greenpulse.repository.ApplicationRepository;
import com.greenpulse.repository.ReleaseRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class ReleaseComparisonService {

    private final ReleaseRecordRepository releaseRepo;
    private final ApplicationRepository appRepo;
    private final CarbonCalculationService carbonService;
    private final AuditLogService auditLogService;

    public ReleaseComparisonService(ReleaseRecordRepository releaseRepo,
                                    ApplicationRepository appRepo,
                                    CarbonCalculationService carbonService,
                                    AuditLogService auditLogService) {
        this.releaseRepo = releaseRepo;
        this.appRepo = appRepo;
        this.carbonService = carbonService;
        this.auditLogService = auditLogService;
    }

    public List<Map<String, Object>> listReleases(Long applicationId) {
        List<ReleaseRecord> list = applicationId != null
                ? releaseRepo.findByApplicationIdOrderByReleasedAtDesc(applicationId)
                : releaseRepo.findAllByOrderByReleasedAtDesc();
        return list.stream().map(this::toReleaseMap).toList();
    }

    @Transactional
    public Map<String, Object> recordRelease(Long applicationId,
                                             String versionTag,
                                             String commitHash,
                                             double avgCpuPercent,
                                             double avgMemoryMb,
                                             double avgResponseTimeMs,
                                             double p95ResponseTimeMs,
                                             double errorRatePercent,
                                             double availabilityPercent,
                                             long buildDurationSeconds,
                                             double requestsPerSecond) {
        ApplicationEntity app = appRepo.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found: " + applicationId));

        double rps = Math.max(1.0, requestsPerSecond);
        double secondsPer1kReq = 1000.0 / rps;
        double energyPer1k = carbonService.estimateEnergyOnly(avgCpuPercent, 2.0, Math.max(0.5, avgMemoryMb / 1024.0), Math.max(1L, Math.round(secondsPer1kReq)));
        double carbonPer1k = carbonService.estimateCarbonOnly(avgCpuPercent, 2.0, Math.max(0.5, avgMemoryMb / 1024.0), Math.max(1L, Math.round(secondsPer1kReq)), null);
        double buildCarbon = carbonService.estimateCarbonOnly(62.0, 2.0, 4.0, Math.max(10L, buildDurationSeconds), null);

        ReleaseRecord rr = new ReleaseRecord();
        rr.setApplication(app);
        rr.setVersionTag(versionTag);
        rr.setCommitHash(commitHash != null && !commitHash.isBlank() ? commitHash : UUID.randomUUID().toString().substring(0, 8));
        rr.setAvgCpuPercent(avgCpuPercent);
        rr.setAvgMemoryMb(avgMemoryMb);
        rr.setAvgResponseTimeMs(avgResponseTimeMs);
        rr.setP95ResponseTimeMs(p95ResponseTimeMs);
        rr.setErrorRatePercent(errorRatePercent);
        rr.setAvailabilityPercent(availabilityPercent > 0 ? availabilityPercent : 99.9);
        rr.setBuildDurationSeconds(buildDurationSeconds);
        rr.setRequestsPerSecond(rps);
        rr.setEstimatedEnergyKwhPer1kReq(energyPer1k);
        rr.setEstimatedCarbonGco2ePer1kReq(carbonPer1k);
        rr.setBuildEstimatedCarbonGco2e(buildCarbon);
        rr.setReleasedAt(Instant.now());

        ReleaseRecord saved = releaseRepo.save(rr);
        auditLogService.log("RELEASE_RECORDED", "RELEASE_RECORD", String.valueOf(saved.getId()),
                app.getName() + " " + versionTag + " recorded");
        return toReleaseMap(saved);
    }

    /**
     * Compares baseline vs candidate release.
     * STRICT GUARDRAIL: Never classifies a release as greener solely due to lower resource consumption
     * if performance (response time) or reliability (error rate / availability) materially degrades.
     */
    public Map<String, Object> compareReleases(Long baselineId, Long candidateId) {
        ReleaseRecord base = releaseRepo.findById(baselineId)
                .orElseThrow(() -> new IllegalArgumentException("Baseline release not found: " + baselineId));
        ReleaseRecord cand = releaseRepo.findById(candidateId)
                .orElseThrow(() -> new IllegalArgumentException("Candidate release not found: " + candidateId));

        double cpuDeltaPct = pctChange(base.getAvgCpuPercent(), cand.getAvgCpuPercent());
        double memDeltaPct = pctChange(base.getAvgMemoryMb(), cand.getAvgMemoryMb());
        double respDeltaPct = pctChange(base.getAvgResponseTimeMs(), cand.getAvgResponseTimeMs());
        double p95DeltaPct = pctChange(base.getP95ResponseTimeMs(), cand.getP95ResponseTimeMs());
        double errorDeltaPts = round(cand.getErrorRatePercent() - base.getErrorRatePercent(), 3);
        double availDeltaPts = round(cand.getAvailabilityPercent() - base.getAvailabilityPercent(), 3);
        double buildDeltaPct = pctChange(base.getBuildDurationSeconds(), cand.getBuildDurationSeconds());
        double energyDeltaPct = pctChange(base.getEstimatedEnergyKwhPer1kReq(), cand.getEstimatedEnergyKwhPer1kReq());
        double carbonDeltaPct = pctChange(base.getEstimatedCarbonGco2ePer1kReq(), cand.getEstimatedCarbonGco2ePer1kReq());

        boolean perfDegraded = respDeltaPct > 15.0 || p95DeltaPct > 15.0;
        boolean reliabilityDegraded = errorDeltaPts > 0.5 || availDeltaPts < -0.2;
        boolean lowerCarbon = carbonDeltaPct < -2.0;
        boolean higherCarbon = carbonDeltaPct > 2.0;

        String verdict;
        String verdictReason;
        String winnerVersion;

        if ((lowerCarbon || cpuDeltaPct < -2.0 || memDeltaPct < -2.0) && (perfDegraded || reliabilityDegraded)) {
            verdict = "PERFORMANCE_OR_RELIABILITY_REGRESSION";
            winnerVersion = base.getVersionTag();
            verdictReason = String.format(
                    "GUARDRAIL TRIGGERED: %s uses lower resources (CPU %+.1f%%, Memory %+.1f%%, Carbon/1k %+.1f%%), but is NOT classified as greener because performance/reliability materially degraded (avg latency %+.1f%%, p95 %+.1f%%, error rate %+.2f pts, availability %+.2f pts). Retain or remediate before promotion.",
                    cand.getVersionTag(), cpuDeltaPct, memDeltaPct, carbonDeltaPct, respDeltaPct, p95DeltaPct, errorDeltaPts, availDeltaPts
            );
        } else if (lowerCarbon) {
            verdict = "CANDIDATE_GREENER_AND_RELIABLE";
            winnerVersion = cand.getVersionTag();
            verdictReason = String.format(
                    "%s is more resource-efficient (%.1f%% lower estimated carbon per 1k requests) while preserving performance (latency %+.1f%%) and reliability (error rate %.2f%%, availability %.2f%%).",
                    cand.getVersionTag(), Math.abs(carbonDeltaPct), respDeltaPct, cand.getErrorRatePercent(), cand.getAvailabilityPercent()
            );
        } else if (higherCarbon) {
            verdict = "BASELINE_MORE_EFFICIENT";
            winnerVersion = base.getVersionTag();
            verdictReason = String.format(
                    "%s increased estimated carbon per 1k requests by %+.1f%% compared to %s. Review CPU/memory allocations and query efficiency.",
                    cand.getVersionTag(), carbonDeltaPct, base.getVersionTag()
            );
        } else {
            verdict = "COMPARABLE_EFFICIENCY";
            winnerVersion = (!perfDegraded && !reliabilityDegraded) ? cand.getVersionTag() : base.getVersionTag();
            verdictReason = String.format(
                    "%s and %s have comparable carbon footprints (%+.1f%% difference) with stable runtime behavior.",
                    base.getVersionTag(), cand.getVersionTag(), carbonDeltaPct
            );
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("applicationName", base.getApplication().getName());
        result.put("baseline", toReleaseMap(base));
        result.put("candidate", toReleaseMap(cand));
        result.put("deltas", Map.of(
                "cpuPercentChange", cpuDeltaPct,
                "memoryPercentChange", memDeltaPct,
                "avgResponseTimePercentChange", respDeltaPct,
                "p95ResponseTimePercentChange", p95DeltaPct,
                "errorRatePointChange", errorDeltaPts,
                "availabilityPointChange", availDeltaPts,
                "buildDurationPercentChange", buildDeltaPct,
                "energyPercentChange", energyDeltaPct,
                "carbonPercentChange", carbonDeltaPct
        ));
        result.put("performanceGuardrailTriggered", perfDegraded || reliabilityDegraded);
        result.put("verdict", verdict);
        result.put("recommendedVersion", winnerVersion);
        result.put("explanation", verdictReason);
        return result;
    }

    private Map<String, Object> toReleaseMap(ReleaseRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("applicationId", r.getApplication().getId());
        m.put("applicationName", r.getApplication().getName());
        m.put("versionTag", r.getVersionTag());
        m.put("commitHash", r.getCommitHash());
        m.put("avgCpuPercent", r.getAvgCpuPercent());
        m.put("avgMemoryMb", r.getAvgMemoryMb());
        m.put("avgResponseTimeMs", r.getAvgResponseTimeMs());
        m.put("p95ResponseTimeMs", r.getP95ResponseTimeMs());
        m.put("errorRatePercent", r.getErrorRatePercent());
        m.put("availabilityPercent", r.getAvailabilityPercent());
        m.put("buildDurationSeconds", r.getBuildDurationSeconds());
        m.put("requestsPerSecond", r.getRequestsPerSecond());
        m.put("estimatedEnergyKwhPer1kReq", r.getEstimatedEnergyKwhPer1kReq());
        m.put("estimatedCarbonGco2ePer1kReq", r.getEstimatedCarbonGco2ePer1kReq());
        m.put("buildEstimatedCarbonGco2e", r.getBuildEstimatedCarbonGco2e());
        m.put("releasedAt", r.getReleasedAt());
        return m;
    }

    private double pctChange(double base, double cand) {
        if (base == 0.0) return 0.0;
        return round(((cand - base) / base) * 100.0, 2);
    }

    private double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
