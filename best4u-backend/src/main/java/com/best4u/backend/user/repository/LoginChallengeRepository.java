package com.best4u.backend.user.repository;

import com.best4u.backend.user.entity.LoginChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;

public interface LoginChallengeRepository extends JpaRepository<LoginChallenge, Long> {
    Optional<LoginChallenge> findByPublicId(String publicId);

    @Modifying
    @Query("delete from LoginChallenge c where c.userId = :userId or c.expiresAt < :cutoff")
    void deleteForUserOrExpired(Long userId, Instant cutoff);
}
