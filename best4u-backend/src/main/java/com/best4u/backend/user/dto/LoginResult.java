package com.best4u.backend.user.dto;

import lombok.Builder;
import lombok.Value;

/** Either a finished session (2FA off) or a challenge the client must answer with the emailed code. */
@Value
@Builder
public class LoginResult {
    boolean requires2fa;
    String challengeId;
    String maskedEmail;
    AuthResponse session;
}
