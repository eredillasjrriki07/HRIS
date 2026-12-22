package com.rdev.hris.identity.infrastructure.messaging;

import com.rdev.hris.identity.application.port.AccountMailer;
import com.rdev.hris.identity.domain.user.Email;
import com.rdev.hris.identity.infrastructure.config.IdentityProperties;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component
class SmtpAccountMailer implements AccountMailer {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("d MMMM uuuu, HH:mm 'UTC'", Locale.ENGLISH).withZone(ZoneOffset.UTC);

    private final JavaMailSender sender;
    private final IdentityProperties.Mail settings;

    SmtpAccountMailer(JavaMailSender sender, IdentityProperties properties) {
        this.sender = sender;
        this.settings = properties.mail();
    }

    @Override
    public void sendInvitation(Email to, String displayName, String rawToken, Instant expiresAt) {
        send(to, "You have been invited to HRIS", """
                Hello %s,

                An HRIS account has been created for you. Choose your password here:

                %s

                This link works once and expires on %s.
                """.formatted(displayName, link(settings.acceptInvitationUrl(), rawToken), TIME.format(expiresAt)));
    }

    @Override
    public void sendAccountActivated(Email to, String displayName) {
        send(to, "Your HRIS account is active", """
                Hello %s,

                Your HRIS account is now active and you can sign in.
                """.formatted(displayName));
    }

    @Override
    public void sendPasswordReset(Email to, String displayName, String rawToken, Instant expiresAt) {
        send(to, "Reset your HRIS password", """
                Hello %s,

                Choose a new password here:

                %s

                This link works once and expires on %s.
                If you did not ask for this, you can ignore this e-mail. Your password has not changed.
                """.formatted(displayName, link(settings.resetPasswordUrl(), rawToken), TIME.format(expiresAt)));
    }

    @Override
    public void sendPasswordChanged(Email to, String displayName) {
        send(to, "Your HRIS password was changed", """
                Hello %s,

                Your HRIS password was just changed.
                If this was not you, contact your administrator immediately.
                """.formatted(displayName));
    }

    @Override
    public void sendAccountLocked(Email to, String displayName, Instant lockedUntil) {
        send(to, "Your HRIS account is temporarily locked", """
                Hello %s,

                Your account was locked after too many failed sign-in attempts. You can try again after %s.
                If this was not you, contact your administrator.
                """.formatted(displayName, TIME.format(lockedUntil)));
    }

    /** In the fragment, so that browsers never send the token to web servers, proxies or as a referrer. */
    private static String link(URI page, String rawToken) {
        return page + "#token=" + rawToken;
    }

    private void send(Email to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(settings.from());
        message.setTo(to.value());
        message.setSubject(subject);
        message.setText(text);
        sender.send(message);
    }
}
