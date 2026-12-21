package com.greenpulse.controller;

import com.greenpulse.dto.CarbonDtos.*;
import com.greenpulse.model.CarbonEstimate;
import com.greenpulse.model.CarbonIntensityRecord;
import com.greenpulse.model.CarbonMethodologyConfig;
import com.greenpulse.service.CarbonCalculationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/carbon")
public class CarbonController {

    private final CarbonCalculationService carbonService;

    public CarbonController(CarbonCalculationService carbonService) {
        this.carbonService = carbonService;
    }

    @PostMapping("/calculate")
    public ResponseEntity<CarbonCalculationResponse> calculate(@Valid @RequestBody CarbonCalculationRequest req) {
        return ResponseEntity.ok(carbonService.calculateAndPersist(req));
    }

    @GetMapping("/methodology")
    public ResponseEntity<CarbonMethodologyConfig> getMethodology() {
        return ResponseEntity.ok(carbonService.getActiveMethodology());
    }

    @PutMapping("/methodology")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','SUSTAINABILITY_ANALYST')")
    public ResponseEntity<CarbonMethodologyConfig> updateMethodology(@Valid @RequestBody UpdateMethodologyRequest req,
                                                                     Authentication auth) {
        return ResponseEntity.ok(carbonService.updateMethodology(req, auth.getName()));
    }

    @GetMapping("/intensity")
    public ResponseEntity<List<CarbonIntensityRecord>> listIntensity() {
        return ResponseEntity.ok(carbonService.listCarbonIntensityRecords());
    }

    @PostMapping("/intensity")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','SUSTAINABILITY_ANALYST','DEVOPS_ENGINEER')")
    public ResponseEntity<CarbonIntensityRecord> addIntensity(@Valid @RequestBody CreateCarbonIntensityRequest req) {
        return ResponseEntity.ok(carbonService.addCarbonIntensity(req));
    }

    @GetMapping("/estimates")
    public ResponseEntity<List<Map<String, Object>>> listEstimates() {
        List<CarbonEstimate> list = carbonService.listRecentCarbonEstimates();
        return ResponseEntity.ok(list.stream().limit(50).map(ce -> Map.<String, Object>of(
                "id", ce.getId(),
                "applicationName", ce.getApplication() != null ? ce.getApplication().getName() : "System",
                "sourceType", ce.getSourceType(),
                "regionCode", ce.getRegionCode(),
                "carbonIntensityGco2PerKwh", ce.getCarbonIntensityGco2PerKwh(),
                "electricityKwh", ce.getElectricityKwh(),
                "carbonEmissionsGco2e", ce.getCarbonEmissionsGco2e(),
                "methodologyVersion", ce.getMethodologyVersion(),
                "inputsJson", ce.getInputsJson(),
                "estimatedAt", ce.getEstimatedAt()
        )).toList());
    }
}
