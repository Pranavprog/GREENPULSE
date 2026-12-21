package com.greenpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "optimization_recommendations")
public class OptimizationRecommendation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "application_id")
    private ApplicationEntity application;

    @Column(name = "rule_code", nullable = false, length = 60)
    private String ruleCode;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(name = "identified_problem", nullable = false, columnDefinition = "TEXT")
    private String identifiedProblem;

    @Column(name = "affected_resource", nullable = false, length = 160)
    private String affectedResource;

    @Column(name = "affected_resource_type", nullable = false, length = 40)
    private String affectedResourceType;

    @Column(name = "affected_resource_id")
    private Long affectedResourceId;

    @Column(name = "current_configuration", nullable = false)
    private String currentConfiguration;

    @Column(name = "recommended_configuration", nullable = false)
    private String recommendedConfiguration;

    @Column(name = "expected_resource_impact", nullable = false)
    private String expectedResourceImpact;

    @Column(name = "estimated_energy_savings_kwh_monthly", nullable = false)
    private double estimatedEnergySavingsKwhMonthly;

    @Column(name = "estimated_carbon_savings_gco2e_monthly", nullable = false)
    private double estimatedCarbonSavingsGco2eMonthly;

    @Column(name = "risk_level", nullable = false, length = 20)
    private String riskLevel;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "approval_status", nullable = false, length = 30)
    private String approvalStatus = "PENDING_APPROVAL";

    @Column(name = "reviewed_by", length = 80)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "is_production_resource", nullable = false)
    private boolean productionResource;

    @Column(name = "baseline_workload_units", nullable = false)
    private double baselineWorkloadUnits = 1.0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ApplicationEntity getApplication() { return application; }
    public void setApplication(ApplicationEntity application) { this.application = application; }
    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getIdentifiedProblem() { return identifiedProblem; }
    public void setIdentifiedProblem(String identifiedProblem) { this.identifiedProblem = identifiedProblem; }
    public String getAffectedResource() { return affectedResource; }
    public void setAffectedResource(String affectedResource) { this.affectedResource = affectedResource; }
    public String getAffectedResourceType() { return affectedResourceType; }
    public void setAffectedResourceType(String affectedResourceType) { this.affectedResourceType = affectedResourceType; }
    public Long getAffectedResourceId() { return affectedResourceId; }
    public void setAffectedResourceId(Long affectedResourceId) { this.affectedResourceId = affectedResourceId; }
    public String getCurrentConfiguration() { return currentConfiguration; }
    public void setCurrentConfiguration(String currentConfiguration) { this.currentConfiguration = currentConfiguration; }
    public String getRecommendedConfiguration() { return recommendedConfiguration; }
    public void setRecommendedConfiguration(String recommendedConfiguration) { this.recommendedConfiguration = recommendedConfiguration; }
    public String getExpectedResourceImpact() { return expectedResourceImpact; }
    public void setExpectedResourceImpact(String expectedResourceImpact) { this.expectedResourceImpact = expectedResourceImpact; }
    public double getEstimatedEnergySavingsKwhMonthly() { return estimatedEnergySavingsKwhMonthly; }
    public void setEstimatedEnergySavingsKwhMonthly(double estimatedEnergySavingsKwhMonthly) { this.estimatedEnergySavingsKwhMonthly = estimatedEnergySavingsKwhMonthly; }
    public double getEstimatedCarbonSavingsGco2eMonthly() { return estimatedCarbonSavingsGco2eMonthly; }
    public void setEstimatedCarbonSavingsGco2eMonthly(double estimatedCarbonSavingsGco2eMonthly) { this.estimatedCarbonSavingsGco2eMonthly = estimatedCarbonSavingsGco2eMonthly; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
    public boolean isProductionResource() { return productionResource; }
    public void setProductionResource(boolean productionResource) { this.productionResource = productionResource; }
    public double getBaselineWorkloadUnits() { return baselineWorkloadUnits; }
    public void setBaselineWorkloadUnits(double baselineWorkloadUnits) { this.baselineWorkloadUnits = baselineWorkloadUnits; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
