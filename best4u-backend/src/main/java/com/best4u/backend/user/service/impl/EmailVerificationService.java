package com.best4u.backend.user.service.impl;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.mail.MailService;
import com.best4u.backend.user.entity.EmailVerificationToken;
import com.best4u.backend.user.entity.User;
import com.best4u.backend.user.repository.EmailVerificationTokenRepository;
import com.best4u.backend.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

/** Email ownership confirmation. Informational: nothing is blocked for unverified users. */
@Service
public class EmailVerificationService {
    private static final Logger log = LoggerFactory.getLogger(EmailVerificationService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailVerificationTokenRepository tokens;
    private final UserRepository users;
    private final MailService mail;

    @Value("${best4u.frontend-url:http://localhost:4200}")
    private String frontendUrl;

    public EmailVerificationService(EmailVerificationTokenRepository tokens, UserRepository users, MailService mail) {
        this.tokens = tokens;
        this.users = users;
        this.mail = mail;
    }

    @Transactional
    public void send(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.isEmailVerified()) return;

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = HexFormat.of().formatHex(bytes);

        tokens.deleteByUserId(userId);
        EmailVerificationToken token = new EmailVerificationToken();
        token.setUserId(userId);
        token.setTokenHash(SessionService.hash(raw));
        token.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        tokens.save(token);
        try {
            mail.send(user.getEmail(), "Confirm your Best4U email",
                    "Open this link within 24 hours to confirm your email address:\n"
                            + frontendUrl + "/auth/verify-email?token=" + raw);
        } catch (RuntimeException e) {
            // A mail outage must not break registration; the user can ask for another link.
            log.warn("Could not send verification email to user {}", userId, e);
        }
    }

    @Transactional
    public void verify(String raw) {
        EmailVerificationToken token = tokens.findByTokenHash(SessionService.hash(raw == null ? "" : raw))
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "This confirmation link is invalid or has expired."));
        User user = users.findById(token.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "This confirmation link is invalid."));
        user.setEmailVerified(true);
        users.save(user);
        tokens.deleteByUserId(user.getId());
    }
}
