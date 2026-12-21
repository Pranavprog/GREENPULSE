package com.greenpulse.repository;

import com.greenpulse.model.ResourceMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ResourceMetricRepository extends JpaRepository<ResourceMetric, Long> {
    List<ResourceMetric> findAllByOrderByMeasuredAtAsc();
    List<ResourceMetric> findByApplicationIdOrderByMeasuredAtAsc(Long applicationId);
    List<ResourceMetric> findTop50ByOrderByMeasuredAtDesc();
}
