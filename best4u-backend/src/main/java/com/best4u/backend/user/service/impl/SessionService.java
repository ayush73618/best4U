package com.best4u.backend.user.service.impl;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.mail.MailService;
import com.best4u.backend.security.JwtService;
import com.best4u.backend.user.dto.AuthResponse;
import com.best4u.backend.user.dto.UserMapper;
import com.best4u.backend.user.entity.PasswordResetToken;
import com.best4u.backend.user.entity.RefreshToken;
import com.best4u.backend.user.entity.User;
import com.best4u.backend.user.repository.PasswordResetTokenRepository;
import com.best4u.backend.user.repository.RefreshTokenRepository;
import com.best4u.backend.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

/** Refresh-token sessions and password reset. */
@Service
public class SessionService {

    public static final long REFRESH_DAYS = 30;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetTokenRepository resetTokens;
    private final UserRepository users;
    private final JwtService jwt;
    private final PasswordEncoder encoder;
    private final MailService mail;

    @Value("${best4u.frontend-url:http://localhost:4200}")
    private String frontendUrl;

    public SessionService(RefreshTokenRepository refreshTokens, PasswordResetTokenRepository resetTokens,
                          UserRepository users, JwtService jwt, PasswordEncoder encoder, MailService mail) {
        this.refreshTokens = refreshTokens;
        this.resetTokens = resetTokens;
        this.users = users;
        this.jwt = jwt;
        this.encoder = encoder;
        this.mail = mail;
    }

    /** Issues a new raw refresh token (the caller puts it in an httpOnly cookie). */
    @Transactional
    public String issueRefreshToken(Long userId) {
        refreshTokens.deleteExpired(Instant.now());
        String raw = newToken();
        RefreshToken t = new RefreshToken();
        t.setUserId(userId);
        t.setTokenHash(hash(raw));
        t.setExpiresAt(Instant.now().plus(REFRESH_DAYS, ChronoUnit.DAYS));
        refreshTokens.save(t);
        return raw;
    }

    /** Opens a session for a user who has just passed the emailed-code check. */
    @Transactional
    public Rotated startSession(Long userId, boolean confirmEmail) {
        User user = users.findById(userId).orElseThrow(SessionService::unauthorized);
        if (confirmEmail && !user.isEmailVerified()) {
            user.setEmailVerified(true);
            users.save(user);
        }
        return new Rotated(UserMapper.toAuthResponse(user, jwt.generateToken(user.getId())), issueRefreshToken(user.getId()));
    }

    /** Rotates: the presented token is consumed and a new pair is produced. */
    @Transactional
    public Rotated rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) throw unauthorized();
        RefreshToken stored = refreshTokens.findByTokenHash(hash(rawToken)).orElseThrow(SessionService::unauthorized);
        if (stored.getExpiresAt().isBefore(Instant.now())) {
            refreshTokens.delete(stored);
            throw unauthorized();
        }
        User user = users.findById(stored.getUserId()).orElseThrow(SessionService::unauthorized);
        refreshTokens.delete(stored);
        String next = issueRefreshToken(user.getId());
        return new Rotated(UserMapper.toAuthResponse(user, jwt.generateToken(user.getId())), next);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken != null && !rawToken.isBlank()) refreshTokens.deleteByTokenHash(hash(rawToken));
    }

    /** Always silent about whether the email exists (no account enumeration). */
    @Transactional
    public void requestPasswordReset(String email) {
        users.findByEmail(email).ifPresent(user -> {
            resetTokens.deleteByUserId(user.getId());
            String raw = newToken();
            PasswordResetToken t = new PasswordResetToken();
            t.setUserId(user.getId());
            t.setTokenHash(hash(raw));
            t.setExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));
            resetTokens.save(t);
            mail.send(user.getEmail(), "Reset your Best4U password",
                    "Use this link within 30 minutes to choose a new password:\n"
                            + frontendUrl + "/auth/reset-password?token=" + raw
                            + "\n\nIf you didn't ask for this, ignore this email.");
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        PasswordResetToken t = resetTokens.findByTokenHash(hash(rawToken))
                .filter(x -> x.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "This reset link is invalid or has expired."));
        User user = users.findById(t.getUserId()).orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid reset link."));
        user.setPasswordHash(encoder.encode(newPassword));
        users.save(user);
        resetTokens.deleteByUserId(user.getId());
        refreshTokens.deleteByUserId(user.getId()); // sign out everywhere
    }

    private static ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Please log in to continue.");
    }

    private static String newToken() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public record Rotated(AuthResponse auth, String refreshToken) {}
}
