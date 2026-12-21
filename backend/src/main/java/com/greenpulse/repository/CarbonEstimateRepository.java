package com.greenpulse.repository;

import com.greenpulse.model.CarbonEstimate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CarbonEstimateRepository extends JpaRepository<CarbonEstimate, Long> {
    List<CarbonEstimate> findAllByOrderByEstimatedAtDesc();
    List<CarbonEstimate> findByApplicationIdOrderByEstimatedAtDesc(Long applicationId);
    List<CarbonEstimate> findBySourceTypeOrderByEstimatedAtDesc(String sourceType);
}
