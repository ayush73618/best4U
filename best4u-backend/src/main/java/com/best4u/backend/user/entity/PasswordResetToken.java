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

@Entity
@Table(name = "password_reset_token", indexes = @Index(columnList = "tokenHash", unique = true))
@Getter
@Setter
@NoArgsConstructor
public class PasswordResetToken extends BaseEntity {
    @Column(nullable = false) private Long userId;
    @Column(nullable = false, length = 64) private String tokenHash;
    @Column(nullable = false) private Instant expiresAt;
}
