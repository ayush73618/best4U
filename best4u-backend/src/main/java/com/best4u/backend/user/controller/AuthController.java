package com.best4u.backend.user.controller;

import com.best4u.backend.common.Best4UResponse;
import com.best4u.backend.user.dto.*;
import com.best4u.backend.user.service.UserService;
import com.best4u.backend.security.AuthUtil;
import com.best4u.backend.user.service.impl.EmailVerificationService;
import com.best4u.backend.user.service.impl.SessionService;
import com.best4u.backend.user.service.impl.TwoFactorService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final String COOKIE = "best4u_refresh";

    private final UserService userService;
    private final SessionService sessionService;
    private final EmailVerificationService verificationService;

    @Value("${best4u.cookie.secure:false}")
    private boolean secureCookie;

    private final TwoFactorService twoFactor;

    public AuthController(UserService userService, SessionService sessionService,
                          EmailVerificationService verificationService, TwoFactorService twoFactor) {
        this.twoFactor = twoFactor;
        this.verificationService = verificationService;
        this.userService = userService;
        this.sessionService = sessionService;
    }

    @PostMapping("/register")
    public Best4UResponse<LoginResult> register(@Valid @RequestBody RegisterRequest request, HttpServletResponse res) {
        AuthResponse auth = userService.register(request);
        if (twoFactor.enabled()) {
            // The account exists but gets no session until the emailed code is entered.
            return Best4UResponse.ok("We emailed you a code to confirm your address.",
                    twoFactor.start(auth.getUserId(), TwoFactorService.REGISTER));
        }
        verificationService.send(auth.getUserId());
        setRefreshCookie(res, sessionService.issueRefreshToken(auth.getUserId()));
        return Best4UResponse.ok("Account created.", LoginResult.builder().session(auth).build());
    }

    @PostMapping("/login")
    public Best4UResponse<LoginResult> login(@Valid @RequestBody LoginRequest request, HttpServletResponse res) {
        AuthResponse auth = userService.login(request);
        if (twoFactor.enabled()) {
            return Best4UResponse.ok("Enter the code we emailed you.",
                    twoFactor.start(auth.getUserId(), TwoFactorService.LOGIN));
        }
        setRefreshCookie(res, sessionService.issueRefreshToken(auth.getUserId()));
        return Best4UResponse.ok("Logged in.", LoginResult.builder().session(auth).build());
    }

    @PostMapping("/2fa/verify")
    public Best4UResponse<AuthResponse> verifyCode(@Valid @RequestBody VerifyCodeRequest request, HttpServletResponse res) {
        var verified = twoFactor.verify(request.getChallengeId(), request.getCode());
        var session = sessionService.startSession(verified.userId(), true); // receiving the emailed code also proves the address
        setRefreshCookie(res, session.refreshToken());
        return Best4UResponse.ok("Signed in.", session.auth());
    }

    @PostMapping("/2fa/resend")
    public Best4UResponse<LoginResult> resendCode(@Valid @RequestBody ResendCodeRequest request) {
        return Best4UResponse.ok("We sent a new code.", twoFactor.resend(request.getChallengeId()));
    }

    /** Exchanges the httpOnly refresh cookie for a fresh access token (and rotates the cookie). */
    @PostMapping("/refresh")
    public Best4UResponse<AuthResponse> refresh(@CookieValue(name = COOKIE, required = false) String token,
                                                HttpServletResponse res) {
        var rotated = sessionService.rotate(token);
        setRefreshCookie(res, rotated.refreshToken());
        return Best4UResponse.ok(rotated.auth());
    }

    @PostMapping("/logout")
    public Best4UResponse<Void> logout(@CookieValue(name = COOKIE, required = false) String token,
                                       HttpServletResponse res) {
        sessionService.logout(token);
        res.addHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString());
        return Best4UResponse.ok("Logged out.", null);
    }

    @PostMapping("/forgot-password")
    public Best4UResponse<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        sessionService.requestPasswordReset(request.getEmail());
        return Best4UResponse.ok("If that email has an account, a reset link is on its way.", null);
    }

    @PostMapping("/reset-password")
    public Best4UResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        sessionService.resetPassword(request.getToken(), request.getPassword());
        return Best4UResponse.ok("Password updated. Please log in.", null);
    }

    @PostMapping("/verify-email")
    public Best4UResponse<Void> verifyEmail(@RequestBody java.util.Map<String, String> body) {
        verificationService.verify(body.get("token"));
        return Best4UResponse.ok("Email confirmed.", null);
    }

    @PostMapping("/resend-verification")
    public Best4UResponse<Void> resendVerification() {
        verificationService.send(AuthUtil.currentUserId());
        return Best4UResponse.ok("Confirmation email sent.", null);
    }

    private void setRefreshCookie(HttpServletResponse res, String raw) {
        res.addHeader(HttpHeaders.SET_COOKIE,
                cookie(raw, Duration.ofDays(SessionService.REFRESH_DAYS)).toString());
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true).secure(secureCookie).sameSite("Lax")
                .path("/api/auth").maxAge(maxAge).build();
    }

    @PostMapping("/apply-seller")
    public Best4UResponse<Void> applyForSeller(@Valid @RequestBody SellerApplicationRequest request) {
        userService.applyForSeller(request);
        return Best4UResponse.ok("Application submitted. We'll review it shortly.", null);
    }

    @GetMapping("/seller-profile")
    public Best4UResponse<SellerProfileResponse> getSellerProfile() {
        return Best4UResponse.ok(userService.getMySellerProfile());
    }

    @GetMapping("/profile")
    public Best4UResponse<ProfileResponse> getProfile() {
        return Best4UResponse.ok(userService.getMyProfile());
    }

    @PutMapping("/profile")
    public Best4UResponse<AuthResponse> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request) {
        return Best4UResponse.ok("Profile updated.", userService.updateProfile(request));
    }
}
