package com.greenpulse.repository;

import com.greenpulse.model.DockerContainer;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DockerContainerRepository extends JpaRepository<DockerContainer, Long> {
    Optional<DockerContainer> findByContainerId(String containerId);
    List<DockerContainer> findByApplicationId(Long applicationId);
    List<DockerContainer> findAllByOrderByLastSyncedAtDesc();
}
