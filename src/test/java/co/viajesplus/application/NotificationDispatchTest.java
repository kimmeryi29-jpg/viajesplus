package co.viajesplus.application;

import co.viajesplus.adapter.persistence.NotificationRepository;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Notification;
import co.viajesplus.domain.model.NotificationStatus;
import co.viajesplus.domain.model.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** T012 · NFR-VIA-003: el aviso se entrega en el siguiente despacho y se reintenta si falla. */
class NotificationDispatchTest {

    private final Instant now = Instant.parse("2026-11-18T15:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final AppUser customer = new AppUser("cliente", "x", "Cliente Prueba", "c@demo.co", Role.CLIENTE);

    @Test
    @DisplayName("Se entrega en el primer despacho (< 60 s con despacho cada 2 s)")
    void deliversOnFirstDispatch() {
        Notification n = new Notification(customer, "Confirmada", "Texto", now);
        NotificationRepository repo = repoReturning(n);
        new NotificationService(repo, new RecordingSender(false), clock, 5).dispatchPending();
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.ENVIADA);
        assertThat(Duration.between(n.getCreatedAt(), n.getSentAt())).isLessThan(Duration.ofSeconds(60));
    }

    @Test
    @DisplayName("Si el canal falla, se reintenta con espera creciente y se marca FALLIDA al agotar intentos")
    void retriesThenFails() {
        Notification n = new Notification(customer, "Confirmada", "Texto", now);
        NotificationService service = new NotificationService(repoReturning(n), new RecordingSender(true), clock, 3);

        service.dispatchPending();
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.PENDIENTE);
        assertThat(n.getNextAttemptAt()).isEqualTo(now.plusSeconds(2));
        service.dispatchPending();
        assertThat(n.getNextAttemptAt()).isEqualTo(now.plusSeconds(4));
        service.dispatchPending();
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.FALLIDA);
        assertThat(n.getAttempts()).isEqualTo(3);
    }

    private NotificationRepository repoReturning(Notification n) {
        NotificationRepository repo = mock(NotificationRepository.class);
        when(repo.findByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAt(eq(NotificationStatus.PENDIENTE), any(), any()))
                .thenAnswer(inv -> n.getStatus() == NotificationStatus.PENDIENTE ? List.of(n) : List.of());
        return repo;
    }

    private record RecordingSender(boolean fail) implements NotificationSender {
        @Override
        public void send(Notification notification) {
            if (fail) throw new IllegalStateException("SMTP caído");
        }

        @Override
        public String channelName() {
            return "prueba";
        }
    }
}
