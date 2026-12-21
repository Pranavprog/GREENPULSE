package com.greenpulse.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public class CarbonDtos {

    public record CarbonCalculationRequest(
            Long applicationId,
            @NotBlank String sourceType,
            Long sourceRefId,
            @Min(0) @Max(100) double cpuUtilizationPercent,
            @Positive double allocatedVcpus,
            @Positive double allocatedMemoryGb,
            @Positive long runtimeSeconds,
            String regionCode,
            Double overrideCarbonIntensity,
            Boolean applyPue
    ) {}

    public record CarbonCalculationResponse(
            Long energyEstimateId,
            Long carbonEstimateId,
            String methodologyVersion,
            String dataClassification,
            double measuredCpuUtilizationPercent,
            double allocatedVcpus,
            double allocatedMemoryGb,
            long runtimeSeconds,
            double runtimeHours,
            double estimatedCpuPowerWatts,
            double estimatedMemoryPowerWatts,
            double baseAveragePowerWatts,
            double pueFactor,
            boolean pueApplied,
            double totalAveragePowerWatts,
            double estimatedElectricityKwh,
            String regionCode,
            double carbonIntensityGco2PerKwh,
            double estimatedCarbonGco2e,
            String assumptionsSummary
    ) {}

    public record UpdateMethodologyRequest(
            @NotBlank String version,
            @NotBlank String name,
            String description,
            @Positive double cpuIdleWattsPerVcpu,
            @Positive double cpuMaxWattsPerVcpu,
            @Positive double memoryWattsPerGb,
            @Min(1) double defaultPue,
            boolean includePue,
            @NotBlank String defaultRegion
    ) {}

    public record CreateCarbonIntensityRequest(
            @NotBlank String regionCode,
            @NotBlank String regionName,
            @Positive double intensityGco2PerKwh,
            @NotBlank String gridSource,
            @Min(0) @Max(100) double renewablePercent,
            String windowLabel,
            boolean lowCarbonWindow
    ) {}
}
