package com.greenpulse.repository;

import com.greenpulse.model.IntegrationConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface IntegrationConfigRepository extends JpaRepository<IntegrationConfig, Long> {
    Optional<IntegrationConfig> findByIntegrationKey(String integrationKey);
}
