package com.greenpulse;

import com.greenpulse.dto.CarbonDtos.CarbonCalculationRequest;
import com.greenpulse.dto.CarbonDtos.CarbonCalculationResponse;
import com.greenpulse.service.CarbonCalculationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Validates the GREENPULSE Carbon Calculation Engine with known analytical inputs.
 */
@SpringBootTest
@ActiveProfiles("test")
class CarbonCalculationEngineTests {

    @Autowired
    private CarbonCalculationService carbonService;

    @Test
    void calculatesKnownEnergyAndCarbonInputsAccuratelyWithPue() {
        // Active methodology GP-EST-v1.0:
        // cpuIdle = 1.15 W/vCPU, cpuMax = 4.20 W/vCPU, mem = 0.392 W/GB, PUE = 1.58
        // Inputs: 2 vCPUs at 50% CPU, 4 GB RAM, 3600s (1 hour), carbon intensity = 500 gCO2e/kWh
        // Expected CPU power = 2 * (1.15 + (4.20 - 1.15) * 0.5) = 2 * 2.675 = 5.35 W
        // Expected Mem power = 4 * 0.392 = 1.568 W
        // Expected Base power = 6.918 W
        // Expected Total power with PUE 1.58 = 6.918 * 1.58 = 10.93044 W
        // Expected Energy (1 hour) = 10.93044 / 1000 = 0.01093044 kWh
        // Expected Carbon (500 g/kWh) = 0.01093044 * 500 = 5.46522 gCO2e
        CarbonCalculationResponse resp = carbonService.calculateAndPersist(new CarbonCalculationRequest(
                null,
                "UNIT_TEST_VERIFICATION",
                999L,
                50.0,
                2.0,
                4.0,
                3600L,
                "TEST-GRID",
                500.0,
                true
        ));

        assertThat(resp.methodologyVersion()).isEqualTo("GP-EST-v1.0");
        assertThat(resp.estimatedCpuPowerWatts()).isCloseTo(5.35, within(0.001));
        assertThat(resp.estimatedMemoryPowerWatts()).isCloseTo(1.568, within(0.001));
        assertThat(resp.baseAveragePowerWatts()).isCloseTo(6.918, within(0.001));
        assertThat(resp.pueApplied()).isTrue();
        assertThat(resp.totalAveragePowerWatts()).isCloseTo(10.9304, within(0.001));
        assertThat(resp.estimatedElectricityKwh()).isCloseTo(0.010930, within(0.00001));
        assertThat(resp.estimatedCarbonGco2e()).isCloseTo(5.4652, within(0.01));
        assertThat(resp.energyEstimateId()).isNotNull();
        assertThat(resp.carbonEstimateId()).isNotNull();
    }

    @Test
    void excludesPueWhenDisabledToPreventDoubleCounting() {
        CarbonCalculationResponse resp = carbonService.calculateAndPersist(new CarbonCalculationRequest(
                null,
                "UNIT_TEST_NO_PUE",
                1000L,
                0.0,
                1.0,
                2.0,
                7200L, // 2 hours
                "TEST-GRID",
                400.0,
                false
        ));

        // CPU idle = 1.15W, Mem = 2 * 0.392 = 0.784W => Base = 1.934W, PUE = 1.0
        // Energy = 1.934 * 2 / 1000 = 0.003868 kWh
        // Carbon = 0.003868 * 400 = 1.5472 gCO2e
        assertThat(resp.pueApplied()).isFalse();
        assertThat(resp.pueFactor()).isEqualTo(1.0);
        assertThat(resp.totalAveragePowerWatts()).isCloseTo(1.934, within(0.001));
        assertThat(resp.estimatedElectricityKwh()).isCloseTo(0.003868, within(0.00001));
        assertThat(resp.estimatedCarbonGco2e()).isCloseTo(1.5472, within(0.01));
    }
}
