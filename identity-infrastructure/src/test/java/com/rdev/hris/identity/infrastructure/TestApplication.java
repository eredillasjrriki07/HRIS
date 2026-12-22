package com.rdev.hris.identity.infrastructure;

import com.rdev.hris.identity.application.port.RequestContext;
import com.rdev.hris.identity.application.port.RequestContextProvider;
import com.rdev.hris.identity.contracts.actor.ActorType;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.contracts.event.IntegrationEvent;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/** Stands in for hris-server and identity-api. */
@SpringBootApplication
class TestApplication {

    final List<IntegrationEvent> integrationEvents = new CopyOnWriteArrayList<>();

    @EventListener
    void on(IntegrationEvent event) {
        integrationEvents.add(event);
    }

    @Bean
    TestActor currentActor() {
        return new TestActor();
    }

    @Bean
    RequestContextProvider requestContextProvider() {
        return () -> new RequestContext("10.0.0.1", "u".repeat(2_000), "trace-1");
    }

    @Bean
    JavaMailSender mailSender() {
        return new CapturingMailSender();
    }

    static class CapturingMailSender extends JavaMailSenderImpl {
        final List<SimpleMailMessage> sent = new CopyOnWriteArrayList<>();
        volatile boolean broken;

        @Override
        public void send(SimpleMailMessage... messages) {
            if (broken) {
                throw new MailSendException("could not deliver " + messages[0].getText());
            }
            sent.addAll(List.of(messages));
        }
    }

    /** Per thread, because some tests act as several users at once. SYSTEM unless someone signed in. */
    static class TestActor implements CurrentActor {
        private record Identity(ActorType type, UUID userId, UUID sessionId) {
        }

        private static final Identity SYSTEM = new Identity(ActorType.SYSTEM, null, null);
        private final ThreadLocal<Identity> current = ThreadLocal.withInitial(() -> SYSTEM);

        void signIn(UUID userId, UUID sessionId) {
            current.set(new Identity(ActorType.USER, userId, sessionId));
        }

        void signOut() {
            current.set(new Identity(ActorType.ANONYMOUS, null, null));
        }

        public ActorType type() { return current.get().type(); }
        public Optional<UUID> userId() { return Optional.ofNullable(current.get().userId()); }
        public Optional<UUID> sessionId() { return Optional.ofNullable(current.get().sessionId()); }
        public boolean has(String permissionCode) { throw new UnsupportedOperationException(); }
    }
}
