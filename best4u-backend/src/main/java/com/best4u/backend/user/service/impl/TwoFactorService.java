package com.best4u.backend.user.service.impl;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.mail.MailService;
import com.best4u.backend.user.dto.LoginResult;
import com.best4u.backend.user.entity.LoginChallenge;
import com.best4u.backend.user.entity.User;
import com.best4u.backend.user.repository.LoginChallengeRepository;
import com.best4u.backend.user.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Emailed one-time codes. In development a fixed code (123456) can be configured so no email
 * is needed; that setting refuses to start outside the local/dev profiles.
 */
@Service
public class TwoFactorService {
    public static final String LOGIN = "LOGIN";
    public static final String REGISTER = "REGISTER";
    static final int MAX_ATTEMPTS = 5;
    static final Duration LIFETIME = Duration.ofMinutes(5);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final LoginChallengeRepository challenges;
    private final UserRepository users;
    private final MailService mail;
    private final Environment env;

    @Value("${best4u.twofa.enabled:true}")
    private boolean enabled;
    @Value("${best4u.twofa.fixed-code:}")
    private String fixedCode;

    public TwoFactorService(LoginChallengeRepository challenges, UserRepository users, MailService mail, Environment env) {
        this.challenges = challenges;
        this.users = users;
        this.mail = mail;
        this.env = env;
    }

    @PostConstruct
    void refuseFixedCodeInProduction() {
        if (fixedCode != null && !fixedCode.isBlank() && !env.acceptsProfiles(Profiles.of("local", "dev", "test"))) {
            throw new IllegalStateException(
                    "best4u.twofa.fixed-code must not be set outside the local/dev profiles.");
        }
    }

    public boolean enabled() {
        return enabled;
    }

    /** Creates a challenge for the user and emails (or, in dev, fixes) the code. */
    @Transactional
    public LoginResult start(Long userId, String purpose) {
        User user = users.findById(userId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        challenges.deleteForUserOrExpired(userId, Instant.now());
        LoginChallenge c = new LoginChallenge();
        c.setPublicId(UUID.randomUUID().toString());
        c.setUserId(userId);
        c.setPurpose(purpose);
        issue(c, user);
        return LoginResult.builder().requires2fa(true).challengeId(c.getPublicId())
                .maskedEmail(mask(user.getEmail())).build();
    }

    @Transactional
    public LoginResult resend(String publicId) {
        LoginChallenge c = open(publicId);
        if (c.getLastSentAt() != null && c.getLastSentAt().plus(RESEND_COOLDOWN).isAfter(Instant.now())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Please wait a few seconds before asking for another code.");
        }
        User user = users.findById(c.getUserId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        c.setAttempts(0);
        issue(c, user);
        return LoginResult.builder().requires2fa(true).challengeId(c.getPublicId())
                .maskedEmail(mask(user.getEmail())).build();
    }

    /** Wrong guesses are counted even though the request fails, so the transaction must not roll back. */
    @Transactional(noRollbackFor = ApiException.class)
    public Verified verify(String publicId, String code) {
        LoginChallenge c = open(publicId);
        if (c.getAttempts() >= MAX_ATTEMPTS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many wrong codes. Please sign in again.");
        }
        boolean ok = MessageDigest.isEqual(
                hash(publicId, code).getBytes(StandardCharsets.UTF_8), c.getCodeHash().getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            c.setAttempts(c.getAttempts() + 1);
            challenges.save(c);
            throw new ApiException(HttpStatus.BAD_REQUEST, "That code is not right. Check it and try again.");
        }
        c.setConsumedAt(Instant.now());
        challenges.save(c);
        return new Verified(c.getUserId(), c.getPurpose());
    }

    private LoginChallenge open(String publicId) {
        LoginChallenge c = challenges.findByPublicId(publicId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "This code has expired. Please sign in again."));
        if (c.getConsumedAt() != null || c.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This code has expired. Please sign in again.");
        }
        return c;
    }

    private void issue(LoginChallenge c, User user) {
        boolean fixed = fixedCode != null && !fixedCode.isBlank();
        String code = fixed ? fixedCode : String.format("%06d", RANDOM.nextInt(1_000_000));
        Instant now = Instant.now();
        c.setCodeHash(hash(c.getPublicId(), code));
        c.setExpiresAt(now.plus(LIFETIME));
        c.setLastSentAt(now);
        challenges.save(c);
        if (!fixed) {
            // A mail outage means the user cannot sign in; let it surface rather than hide it.
            mail.send(user.getEmail(), "Your Best4U verification code",
                    "Your verification code is " + code + ".\nIt expires in 5 minutes. "
                            + "If you did not try to sign in, you can ignore this email.");
        }
    }

    private static String hash(String publicId, String code) {
        return SessionService.hash(publicId + ":" + code);
    }

    static String mask(String email) {
        int at = email.indexOf('@');
        if (at < 2) return email;
        return email.charAt(0) + "***" + email.substring(at);
    }

    public record Verified(Long userId, String purpose) {}
}
