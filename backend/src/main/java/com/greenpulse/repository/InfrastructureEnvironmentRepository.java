package com.greenpulse.repository;

import com.greenpulse.model.InfrastructureEnvironment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface InfrastructureEnvironmentRepository extends JpaRepository<InfrastructureEnvironment, Long> {
    List<InfrastructureEnvironment> findByApplicationId(Long applicationId);
    List<InfrastructureEnvironment> findByEnvironmentType(String environmentType);
}
