package com.greenpulse.repository;

import com.greenpulse.model.SlackNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SlackNotificationRepository extends JpaRepository<SlackNotification, Long> {
    List<SlackNotification> findTop100ByOrderBySentAtDesc();
}
