package com.momentum.backend.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
	Optional<AppUser> findByEmailAndDeletedAtIsNull(String email);
	boolean existsByEmailAndDeletedAtIsNull(String email);
}
