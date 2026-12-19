package com.best4u.backend.mail;

/** Outgoing email. Swap the implementation for SMTP/SES/SendGrid in production. */
public interface MailService {
    void send(String to, String subject, String body);
}
