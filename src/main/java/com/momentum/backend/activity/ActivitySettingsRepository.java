package com.momentum.backend.activity;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivitySettingsRepository extends JpaRepository<ActivitySettings, UUID> {
	Optional<ActivitySettings> findByUserIdAndDeletedAtIsNull(UUID userId);
}
