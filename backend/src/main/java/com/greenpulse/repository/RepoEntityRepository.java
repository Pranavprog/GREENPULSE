package com.greenpulse.repository;

import com.greenpulse.model.RepositoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RepoEntityRepository extends JpaRepository<RepositoryEntity, Long> {
    List<RepositoryEntity> findByApplicationId(Long applicationId);
}
