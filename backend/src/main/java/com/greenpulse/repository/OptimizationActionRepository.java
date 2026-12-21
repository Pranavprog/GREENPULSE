package com.greenpulse.repository;

import com.greenpulse.model.OptimizationAction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OptimizationActionRepository extends JpaRepository<OptimizationAction, Long> {
    List<OptimizationAction> findAllByOrderByExecutedAtDesc();
    List<OptimizationAction> findByRecommendationId(Long recommendationId);
}
