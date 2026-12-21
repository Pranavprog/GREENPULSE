package com.greenpulse.repository;

import com.greenpulse.model.ReleaseRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ReleaseRecordRepository extends JpaRepository<ReleaseRecord, Long> {
    List<ReleaseRecord> findByApplicationIdOrderByReleasedAtDesc(Long applicationId);
    List<ReleaseRecord> findAllByOrderByReleasedAtDesc();
}
