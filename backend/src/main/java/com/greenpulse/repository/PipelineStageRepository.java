package com.greenpulse.repository;

import com.greenpulse.model.PipelineStage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PipelineStageRepository extends JpaRepository<PipelineStage, Long> {
    List<PipelineStage> findByBuildIdOrderByStageOrderAsc(Long buildId);
}
