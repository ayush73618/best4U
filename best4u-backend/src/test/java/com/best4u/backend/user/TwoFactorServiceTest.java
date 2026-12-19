package com.best4u.backend.user;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.mail.MailService;
import com.best4u.backend.user.entity.LoginChallenge;
import com.best4u.backend.user.entity.User;
import com.best4u.backend.user.repository.LoginChallengeRepository;
import com.best4u.backend.user.repository.UserRepository;
import com.best4u.backend.user.service.impl.TwoFactorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TwoFactorServiceTest {
    final LoginChallengeRepository repo = mock(LoginChallengeRepository.class);
    final UserRepository users = mock(UserRepository.class);
    final MailService mail = mock(MailService.class);
    final Environment env = mock(Environment.class);
    final Map<String, LoginChallenge> store = new HashMap<>();
    TwoFactorService service;

    @BeforeEach
    void setUp() {
        User u = new User();
        u.setEmail("buyer@example.com");
        when(users.findById(5L)).thenReturn(Optional.of(u));
        when(repo.save(any())).thenAnswer(inv -> {
            LoginChallenge c = inv.getArgument(0);
            store.put(c.getPublicId(), c);
            return c;
        });
        when(repo.findByPublicId(anyString())).thenAnswer(inv -> Optional.ofNullable(store.get(inv.<String>getArgument(0))));
        service = new TwoFactorService(repo, users, mail, env);
        ReflectionTestUtils.setField(service, "enabled", true);
    }

    String start() {
        return service.start(5L, TwoFactorService.LOGIN).getChallengeId();
    }

    @Test
    void fixedDevCodeWorksAndSendsNoEmail() {
        ReflectionTestUtils.setField(service, "fixedCode", "123456");
        String id = start();
        verifyNoInteractions(mail);
        assertEquals(5L, service.verify(id, "123456").userId());
    }

    @Test
    void randomCodeIsEmailedAndAccepted() {
        ReflectionTestUtils.setField(service, "fixedCode", "");
        String id = start();
        var body = ArgumentCaptor.forClass(String.class);
        verify(mail).send(eq("buyer@example.com"), anyString(), body.capture());
        var m = Pattern.compile("\\d{6}").matcher(body.getValue());
        assertTrue(m.find());
        assertEquals(5L, service.verify(id, m.group()).userId());
    }

    @Test
    void wrongCodeIsRejectedAndCountedUntilLocked() {
        ReflectionTestUtils.setField(service, "fixedCode", "123456");
        String id = start();
        for (int i = 0; i < 5; i++) {
            assertEquals(400, assertThrows(ApiException.class, () -> service.verify(id, "000000")).getStatus().value());
        }
        // Even the right code is refused after five misses.
        assertEquals(429, assertThrows(ApiException.class, () -> service.verify(id, "123456")).getStatus().value());
    }

    @Test
    void codeWorksOnlyOnce() {
        ReflectionTestUtils.setField(service, "fixedCode", "123456");
        String id = start();
        service.verify(id, "123456");
        assertThrows(ApiException.class, () -> service.verify(id, "123456"));
    }

    @Test
    void expiredChallengeIsRefused() {
        ReflectionTestUtils.setField(service, "fixedCode", "123456");
        String id = start();
        store.get(id).setExpiresAt(Instant.now().minusSeconds(1));
        assertThrows(ApiException.class, () -> service.verify(id, "123456"));
    }

    @Test
    void unknownChallengeIsRefused() {
        assertThrows(ApiException.class, () -> service.verify("nope", "123456"));
    }

    @Test
    void resendIsRateLimited() {
        ReflectionTestUtils.setField(service, "fixedCode", "");
        String id = start();
        assertEquals(429, assertThrows(ApiException.class, () -> service.resend(id)).getStatus().value());
        store.get(id).setLastSentAt(Instant.now().minusSeconds(60));
        assertTrue(service.resend(id).isRequires2fa());
    }

    @Test
    void fixedCodeCannotBeUsedOutsideDev() {
        ReflectionTestUtils.setField(service, "fixedCode", "123456");
        when(env.acceptsProfiles(any(Profiles.class))).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> ReflectionTestUtils.invokeMethod(service, "refuseFixedCodeInProduction"));
        when(env.acceptsProfiles(any(Profiles.class))).thenReturn(true);
        assertDoesNotThrow(() -> ReflectionTestUtils.invokeMethod(service, "refuseFixedCodeInProduction"));
    }
}
