package com.greenpulse.repository;

import com.greenpulse.model.CarbonIntensityRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CarbonIntensityRecordRepository extends JpaRepository<CarbonIntensityRecord, Long> {
    List<CarbonIntensityRecord> findByRegionCodeOrderByRecordedAtDesc(String regionCode);
    Optional<CarbonIntensityRecord> findFirstByRegionCodeOrderByRecordedAtDesc(String regionCode);
    List<CarbonIntensityRecord> findAllByOrderByRecordedAtDesc();
    List<CarbonIntensityRecord> findByRegionCodeAndLowCarbonWindowTrueOrderByIntensityGco2PerKwhAsc(String regionCode);
}
