package com.greenpulse.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.greenpulse.config.GreenPulseProperties;
import com.greenpulse.dto.CarbonDtos.*;
import com.greenpulse.model.*;
import com.greenpulse.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GREENPULSE Energy and Carbon Estimation Engine.
 *
 * Implements the documented estimation model:
 *   CPU Power (W) = allocated_vCPUs * (P_idle_vcpu + (P_max_vcpu - P_idle_vcpu) * (cpu_util_pct / 100))
 *   Memory Power (W) = allocated_memory_GB * memory_watts_per_GB
 *   Base Average Power (W) = CPU Power + Memory Power
 *   Total Average Power (W) = Base Average Power * PUE (applied once when enabled, never double-counted)
 *   Electricity Consumption (kWh) = Total Average Power (W) * Runtime (hours) / 1000
 *   Carbon Emissions (gCO2e) = Electricity Consumption (kWh) * Carbon Intensity (gCO2e/kWh)
 *
 * Note: CPU and memory utilization do NOT directly measure wall-plug electricity.
 * Every calculation persists its methodology version, coefficients, and inputs for full auditability.
 */
@Service
public class CarbonCalculationService {

    private final CarbonMethodologyConfigRepository methodologyRepo;
    private final CarbonIntensityRecordRepository intensityRepo;
    private final EnergyEstimateRepository energyRepo;
    private final CarbonEstimateRepository carbonRepo;
    private final ApplicationRepository applicationRepo;
    private final GreenPulseProperties properties;
    private final ObjectMapper objectMapper;
    private final AuditLogService auditLogService;

    public CarbonCalculationService(CarbonMethodologyConfigRepository methodologyRepo,
                                    CarbonIntensityRecordRepository intensityRepo,
                                    EnergyEstimateRepository energyRepo,
                                    CarbonEstimateRepository carbonRepo,
                                    ApplicationRepository applicationRepo,
                                    GreenPulseProperties properties,
                                    ObjectMapper objectMapper,
                                    AuditLogService auditLogService) {
        this.methodologyRepo = methodologyRepo;
        this.intensityRepo = intensityRepo;
        this.energyRepo = energyRepo;
        this.carbonRepo = carbonRepo;
        this.applicationRepo = applicationRepo;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.auditLogService = auditLogService;
    }

    public CarbonMethodologyConfig getActiveMethodology() {
        return methodologyRepo.findFirstByActiveTrueOrderByUpdatedAtDesc()
                .orElseGet(() -> {
                    CarbonMethodologyConfig fallback = new CarbonMethodologyConfig();
                    fallback.setVersion("GP-EST-v1.0");
                    fallback.setName("GreenPulse Default Estimation Model");
                    fallback.setCpuIdleWattsPerVcpu(1.15);
                    fallback.setCpuMaxWattsPerVcpu(4.20);
                    fallback.setMemoryWattsPerGb(0.392);
                    fallback.setDefaultPue(properties.getCarbon().getDefaultPue());
                    fallback.setIncludePue(true);
                    fallback.setDefaultRegion(properties.getCarbon().getDefaultRegion());
                    fallback.setActive(true);
                    return fallback;
                });
    }

    public double resolveCarbonIntensity(String regionCode) {
        String effectiveRegion = (regionCode == null || regionCode.isBlank())
                ? getActiveMethodology().getDefaultRegion()
                : regionCode.trim().toUpperCase();
        return intensityRepo.findFirstByRegionCodeOrderByRecordedAtDesc(effectiveRegion)
                .map(CarbonIntensityRecord::getIntensityGco2PerKwh)
                .orElse(properties.getCarbon().getDefaultIntensity());
    }

    @Transactional
    public CarbonCalculationResponse calculateAndPersist(CarbonCalculationRequest req) {
        CarbonMethodologyConfig config = getActiveMethodology();
        double clampedCpu = Math.max(0.0, Math.min(100.0, req.cpuUtilizationPercent()));
        double allocatedVcpus = Math.max(0.1, req.allocatedVcpus());
        double allocatedMemoryGb = Math.max(0.05, req.allocatedMemoryGb());
        long runtimeSeconds = Math.max(1L, req.runtimeSeconds());

        String regionCode = (req.regionCode() == null || req.regionCode().isBlank())
                ? config.getDefaultRegion()
                : req.regionCode().trim().toUpperCase();

        double intensity = (req.overrideCarbonIntensity() != null && req.overrideCarbonIntensity() > 0)
                ? req.overrideCarbonIntensity()
                : resolveCarbonIntensity(regionCode);

        boolean applyPue = req.applyPue() != null ? req.applyPue() : config.isIncludePue();
        double pueFactor = applyPue ? Math.max(1.0, config.getDefaultPue()) : 1.0;

        // Core Estimation Formula
        double cpuPowerWatts = allocatedVcpus * (
                config.getCpuIdleWattsPerVcpu()
                        + (config.getCpuMaxWattsPerVcpu() - config.getCpuIdleWattsPerVcpu()) * (clampedCpu / 100.0)
        );
        double memoryPowerWatts = allocatedMemoryGb * config.getMemoryWattsPerGb();
        double baseAveragePowerWatts = cpuPowerWatts + memoryPowerWatts;
        double totalAveragePowerWatts = baseAveragePowerWatts * pueFactor; // Applied once; prevents double-counting

        double runtimeHours = runtimeSeconds / 3600.0;
        double electricityKwh = (totalAveragePowerWatts * runtimeHours) / 1000.0;
        double carbonGco2e = electricityKwh * intensity;

        ApplicationEntity app = req.applicationId() != null
                ? applicationRepo.findById(req.applicationId()).orElse(null)
                : null;

        Map<String, Object> assumptions = new LinkedHashMap<>();
        assumptions.put("classification", "ESTIMATED_MODEL_OUTPUT");
        assumptions.put("disclaimer", "Derived from measured resource utilization via documented hardware power assumptions, not direct wattmeter telemetry.");
        assumptions.put("methodologyVersion", config.getVersion());
        assumptions.put("cpuUtilizationPercent_measured", round(clampedCpu, 2));
        assumptions.put("allocatedVcpus", allocatedVcpus);
        assumptions.put("allocatedMemoryGb", allocatedMemoryGb);
        assumptions.put("cpuIdleWattsPerVcpu", config.getCpuIdleWattsPerVcpu());
        assumptions.put("cpuMaxWattsPerVcpu", config.getCpuMaxWattsPerVcpu());
        assumptions.put("memoryWattsPerGb", config.getMemoryWattsPerGb());
        assumptions.put("pueApplied", applyPue);
        assumptions.put("pueFactor", pueFactor);
        assumptions.put("runtimeSeconds", runtimeSeconds);
        assumptions.put("regionCode", regionCode);
        assumptions.put("carbonIntensityGco2PerKwh", intensity);

        String assumptionsJson = serializeJson(assumptions);

        EnergyEstimate energyEstimate = new EnergyEstimate();
        energyEstimate.setApplication(app);
        energyEstimate.setSourceType(req.sourceType());
        energyEstimate.setSourceRefId(req.sourceRefId());
        energyEstimate.setMethodologyVersion(config.getVersion());
        energyEstimate.setCpuPowerWatts(round(cpuPowerWatts, 4));
        energyEstimate.setMemoryPowerWatts(round(memoryPowerWatts, 4));
        energyEstimate.setBaseAveragePowerWatts(round(baseAveragePowerWatts, 4));
        energyEstimate.setPueFactor(pueFactor);
        energyEstimate.setPueApplied(applyPue);
        energyEstimate.setTotalAveragePowerWatts(round(totalAveragePowerWatts, 4));
        energyEstimate.setRuntimeHours(round(runtimeHours, 6));
        energyEstimate.setElectricityKwh(round(electricityKwh, 6));
        energyEstimate.setAssumptionsJson(assumptionsJson);
        energyEstimate.setCalculatedAt(Instant.now());
        energyEstimate = energyRepo.save(energyEstimate);

        CarbonEstimate carbonEstimate = new CarbonEstimate();
        carbonEstimate.setApplication(app);
        carbonEstimate.setEnergyEstimate(energyEstimate);
        carbonEstimate.setSourceType(req.sourceType());
        carbonEstimate.setSourceRefId(req.sourceRefId());
        carbonEstimate.setRegionCode(regionCode);
        carbonEstimate.setCarbonIntensityGco2PerKwh(intensity);
        carbonEstimate.setElectricityKwh(energyEstimate.getElectricityKwh());
        carbonEstimate.setCarbonEmissionsGco2e(round(carbonGco2e, 4));
        carbonEstimate.setMethodologyVersion(config.getVersion());
        carbonEstimate.setInputsJson(assumptionsJson);
        carbonEstimate.setEstimatedAt(Instant.now());
        carbonEstimate = carbonRepo.save(carbonEstimate);

        return new CarbonCalculationResponse(
                energyEstimate.getId(),
                carbonEstimate.getId(),
                config.getVersion(),
                "ESTIMATED_FROM_MEASURED_UTILIZATION",
                round(clampedCpu, 2),
                allocatedVcpus,
                allocatedMemoryGb,
                runtimeSeconds,
                energyEstimate.getRuntimeHours(),
                energyEstimate.getCpuPowerWatts(),
                energyEstimate.getMemoryPowerWatts(),
                energyEstimate.getBaseAveragePowerWatts(),
                pueFactor,
                applyPue,
                energyEstimate.getTotalAveragePowerWatts(),
                energyEstimate.getElectricityKwh(),
                regionCode,
                intensity,
                carbonEstimate.getCarbonEmissionsGco2e(),
                String.format("Model %s | CPU=%.2fW + Mem=%.2fW | PUE=%s (%.2f) | Grid=%.1f gCO2e/kWh (%s)",
                        config.getVersion(), cpuPowerWatts, memoryPowerWatts,
                        applyPue ? "applied" : "excluded", pueFactor, intensity, regionCode)
        );
    }

    /**
     * Pure estimation helper (no DB persistence) for projecting savings or comparing scenarios.
     */
    public double estimateCarbonOnly(double cpuUtilPct, double vcpus, double memGb, long runtimeSeconds, String regionCode) {
        CarbonMethodologyConfig config = getActiveMethodology();
        double clampedCpu = Math.max(0.0, Math.min(100.0, cpuUtilPct));
        double cpuW = vcpus * (config.getCpuIdleWattsPerVcpu()
                + (config.getCpuMaxWattsPerVcpu() - config.getCpuIdleWattsPerVcpu()) * (clampedCpu / 100.0));
        double memW = memGb * config.getMemoryWattsPerGb();
        double pue = config.isIncludePue() ? Math.max(1.0, config.getDefaultPue()) : 1.0;
        double kwh = ((cpuW + memW) * pue * (runtimeSeconds / 3600.0)) / 1000.0;
        double intensity = resolveCarbonIntensity(regionCode);
        return round(kwh * intensity, 4);
    }

    public double estimateEnergyOnly(double cpuUtilPct, double vcpus, double memGb, long runtimeSeconds) {
        CarbonMethodologyConfig config = getActiveMethodology();
        double clampedCpu = Math.max(0.0, Math.min(100.0, cpuUtilPct));
        double cpuW = vcpus * (config.getCpuIdleWattsPerVcpu()
                + (config.getCpuMaxWattsPerVcpu() - config.getCpuIdleWattsPerVcpu()) * (clampedCpu / 100.0));
        double memW = memGb * config.getMemoryWattsPerGb();
        double pue = config.isIncludePue() ? Math.max(1.0, config.getDefaultPue()) : 1.0;
        return round(((cpuW + memW) * pue * (runtimeSeconds / 3600.0)) / 1000.0, 6);
    }

    @Transactional
    public CarbonMethodologyConfig updateMethodology(UpdateMethodologyRequest req, String username) {
        if (req.cpuMaxWattsPerVcpu() <= req.cpuIdleWattsPerVcpu()) {
            throw new IllegalArgumentException("CPU max watts per vCPU must be greater than idle watts per vCPU");
        }
        CarbonMethodologyConfig config = methodologyRepo.findByVersion(req.version().trim())
                .orElseGet(CarbonMethodologyConfig::new);

        // Deactivate previous versions
        methodologyRepo.findAll().forEach(existing -> {
            if (!existing.getVersion().equals(req.version().trim())) {
                existing.setActive(false);
                methodologyRepo.save(existing);
            }
        });

        config.setVersion(req.version().trim());
        config.setName(req.name().trim());
        config.setDescription(req.description());
        config.setCpuIdleWattsPerVcpu(req.cpuIdleWattsPerVcpu());
        config.setCpuMaxWattsPerVcpu(req.cpuMaxWattsPerVcpu());
        config.setMemoryWattsPerGb(req.memoryWattsPerGb());
        config.setDefaultPue(req.defaultPue());
        config.setIncludePue(req.includePue());
        config.setDefaultRegion(req.defaultRegion().trim().toUpperCase());
        config.setActive(true);
        config.setUpdatedBy(username);
        config.setUpdatedAt(Instant.now());

        CarbonMethodologyConfig saved = methodologyRepo.save(config);
        auditLogService.log("METHODOLOGY_UPDATED", "CARBON_METHODOLOGY", saved.getVersion(),
                String.format("Updated coefficients: idle=%.2fW, max=%.2fW, mem=%.3fW/GB, PUE=%.2f (include=%s), region=%s",
                        saved.getCpuIdleWattsPerVcpu(), saved.getCpuMaxWattsPerVcpu(), saved.getMemoryWattsPerGb(),
                        saved.getDefaultPue(), saved.isIncludePue(), saved.getDefaultRegion()));
        return saved;
    }

    @Transactional
    public CarbonIntensityRecord addCarbonIntensity(CreateCarbonIntensityRequest req) {
        CarbonIntensityRecord record = new CarbonIntensityRecord();
        record.setRegionCode(req.regionCode().trim().toUpperCase());
        record.setRegionName(req.regionName().trim());
        record.setIntensityGco2PerKwh(req.intensityGco2PerKwh());
        record.setGridSource(req.gridSource().trim());
        record.setRenewablePercent(req.renewablePercent());
        record.setWindowLabel(req.windowLabel());
        record.setLowCarbonWindow(req.lowCarbonWindow());
        record.setRecordedAt(Instant.now());
        CarbonIntensityRecord saved = intensityRepo.save(record);
        auditLogService.log("CARBON_INTENSITY_ADDED", "CARBON_INTENSITY", String.valueOf(saved.getId()),
                saved.getRegionCode() + ": " + saved.getIntensityGco2PerKwh() + " gCO2e/kWh");
        return saved;
    }

    public List<CarbonIntensityRecord> listCarbonIntensityRecords() {
        return intensityRepo.findAllByOrderByRecordedAtDesc();
    }

    public List<CarbonEstimate> listRecentCarbonEstimates() {
        return carbonRepo.findAllByOrderByEstimatedAtDesc();
    }

    public List<EnergyEstimate> listRecentEnergyEstimates() {
        return energyRepo.findAllByOrderByCalculatedAtDesc();
    }

    private String serializeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private double round(double value, int places) {
        double factor = Math.pow(10, places);
        return Math.round(value * factor) / factor;
    }
}
