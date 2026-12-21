package com.greenpulse.repository;

import com.greenpulse.model.CarbonMethodologyConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CarbonMethodologyConfigRepository extends JpaRepository<CarbonMethodologyConfig, Long> {
    Optional<CarbonMethodologyConfig> findFirstByActiveTrueOrderByUpdatedAtDesc();
    Optional<CarbonMethodologyConfig> findByVersion(String version);
}
