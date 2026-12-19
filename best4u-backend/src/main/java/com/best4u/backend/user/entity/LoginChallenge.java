package com.best4u.backend.user.entity;

import com.best4u.backend.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** One pending emailed-code check. The code itself is never stored, only its hash. */
@Entity
@Table(name = "login_challenge", indexes = @Index(columnList = "userId"))
@Getter
@Setter
@NoArgsConstructor
public class LoginChallenge extends BaseEntity {
    @Column(nullable = false, length = 36, unique = true) private String publicId;
    @Column(nullable = false) private Long userId;
    @Column(nullable = false, length = 16) private String purpose; // LOGIN or REGISTER
    @Column(nullable = false, length = 64) private String codeHash;
    @Column(nullable = false) private Instant expiresAt;
    @Column(nullable = false) private int attempts;
    private Instant lastSentAt;
    private Instant consumedAt;
}
