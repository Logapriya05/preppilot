package com.preppilot.identity.infrastructure;

import com.preppilot.identity.application.ResetMailer;
import com.preppilot.shared.config.PrepPilotProperties;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
class SmtpResetMailer implements ResetMailer {
    private final JavaMailSender mail;
    private final PrepPilotProperties properties;

    SmtpResetMailer(JavaMailSender mail, PrepPilotProperties properties) {
        this.mail = mail;
        this.properties = properties;
    }

    @Override
    public void send(String email, String token) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mailFrom());
        message.setTo(email);
        message.setSubject("Reset your PrepPilot password");
        // The token follows a #, so browsers never send it to a server in a URL or a referrer.
        message.setText("""
                Use this link to choose a new PrepPilot password. It works once, for 30 minutes.

                %s/reset-password#%s

                If you did not ask for this, ignore this email. Your password stays the same.
                """.formatted(properties.publicUrl(), token));
        mail.send(message);
    }
}
