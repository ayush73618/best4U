package com.best4u.backend.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Used when no SMTP server is configured. The body contains password-reset and
 * verification links, so it is only logged when explicitly enabled (local dev).
 */
@Service
@ConditionalOnProperty(name = "best4u.mail.mode", havingValue = "log", matchIfMissing = true)
public class LoggingMailService implements MailService {
    private static final Logger log = LoggerFactory.getLogger(LoggingMailService.class);

    @Value("${best4u.mail.log-body:false}")
    private boolean logBody;

    @Override
    public void send(String to, String subject, String body) {
        if (logBody) {
            log.info("EMAIL (not sent) to={} subject={}\n{}", to, subject, body);
        } else {
            log.warn("EMAIL NOT SENT (best4u.mail.mode=log) subject={}", subject);
        }
    }
}
