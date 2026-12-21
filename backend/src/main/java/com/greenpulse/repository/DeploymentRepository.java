package com.greenpulse.repository;

import com.greenpulse.model.Deployment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DeploymentRepository extends JpaRepository<Deployment, Long> {
    List<Deployment> findAllByOrderByCreatedAtDesc();
    List<Deployment> findByApplicationIdOrderByCreatedAtDesc(Long applicationId);
    List<Deployment> findByEnvironmentIdOrderByCreatedAtDesc(Long environmentId);
}
