package com.greenpulse.repository;

import com.greenpulse.model.EnergyEstimate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EnergyEstimateRepository extends JpaRepository<EnergyEstimate, Long> {
    List<EnergyEstimate> findAllByOrderByCalculatedAtDesc();
    List<EnergyEstimate> findByApplicationIdOrderByCalculatedAtDesc(Long applicationId);
}
