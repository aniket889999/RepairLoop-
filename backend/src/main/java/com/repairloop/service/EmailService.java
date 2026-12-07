package com.repairloop.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.repairloop.config.AppProperties;

/**
 * Sends plain-text email over SMTP when {@code SMTP_HOST} is configured. Sending is
 * asynchronous so a slow mail server never delays an API response, and failures are
 * logged rather than surfaced to the caller.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> sender;
    private final AppProperties.Mail cfg;
    private final boolean configured;

    public EmailService(ObjectProvider<JavaMailSender> sender, AppProperties props,
                        @Value("${spring.mail.host:}") String smtpHost) {
        this.sender = sender;
        this.cfg = props.mail();
        this.configured = smtpHost != null && !smtpHost.isBlank();
    }

    public boolean isConfigured() {
        return configured;
    }

    public boolean notificationsEnabled() {
        return configured && cfg.notifications();
    }

    @Async
    public void send(String to, String subject, String body) {
        if (!configured) {
            if (cfg.logContent()) {
                log.info("Email (SMTP not configured, logged instead)\nTo: {}\nSubject: {}\n\n{}", to, subject, body);
            } else {
                log.debug("SMTP not configured; email '{}' to {} not sent", subject, to);
            }
            return;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(cfg.from());
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(body);
            sender.getObject().send(msg);
        } catch (RuntimeException ex) {
            log.warn("Could not send email '{}' to {}: {}", subject, to, ex.getMessage());
        }
    }
}
