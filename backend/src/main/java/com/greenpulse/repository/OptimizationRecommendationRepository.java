package com.greenpulse.repository;

import com.greenpulse.model.OptimizationRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OptimizationRecommendationRepository extends JpaRepository<OptimizationRecommendation, Long> {
    List<OptimizationRecommendation> findAllByOrderByCreatedAtDesc();
    List<OptimizationRecommendation> findByApprovalStatusOrderByCreatedAtDesc(String approvalStatus);
    boolean existsByRuleCodeAndAffectedResourceAndApprovalStatus(String ruleCode, String affectedResource, String approvalStatus);
}
