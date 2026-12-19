package com.best4u.backend.user.entity;

import com.best4u.backend.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "email_verification_token")
@Getter
@Setter
@NoArgsConstructor
public class EmailVerificationToken extends BaseEntity {
    @Column(nullable = false) private Long userId;
    @Column(nullable = false, length = 64, unique = true) private String tokenHash;
    @Column(nullable = false) private Instant expiresAt;
}
