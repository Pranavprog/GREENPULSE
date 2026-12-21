package com.greenpulse.repository;

import com.greenpulse.model.JenkinsBuild;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface JenkinsBuildRepository extends JpaRepository<JenkinsBuild, Long> {
    List<JenkinsBuild> findAllByOrderByStartedAtDesc();
    List<JenkinsBuild> findByApplicationIdOrderByStartedAtDesc(Long applicationId);
    Optional<JenkinsBuild> findByJobNameAndBuildNumber(String jobName, int buildNumber);
}
