package com.greenpulse.repository;

import com.greenpulse.model.ApplicationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ApplicationRepository extends JpaRepository<ApplicationEntity, Long> {
    Optional<ApplicationEntity> findByCode(String code);
    Optional<ApplicationEntity> findByName(String name);
}
