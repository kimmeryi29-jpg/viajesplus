package co.viajesplus.domain.model;

import jakarta.persistence.*;

import java.time.Duration;
import java.time.Instant;

/** Bandeja de salida (outbox) de avisos. Se reintenta con espera creciente (NFR-VIA-003). */
@Entity
@Table(name = "notification")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "recipient_id")
    private AppUser recipient;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false, length = 2000)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "last_error", length = 200)
    private String lastError;

    protected Notification() {
    }

    public Notification(AppUser recipient, String subject, String body, Instant now) {
        this.recipient = recipient;
        this.subject = subject;
        this.body = body;
        this.status = NotificationStatus.PENDIENTE;
        this.createdAt = now;
        this.nextAttemptAt = now;
    }

    public void markSent(Instant now) {
        this.attempts++;
        this.status = NotificationStatus.ENVIADA;
        this.sentAt = now;
        this.lastError = null;
    }

    public void markFailed(String error, int maxAttempts, Instant now) {
        this.attempts++;
        this.lastError = error == null ? "error" : error.substring(0, Math.min(error.length(), 200));
        if (attempts >= maxAttempts) {
            this.status = NotificationStatus.FALLIDA;
        } else {
            // 2 s, 4 s, 8 s, 16 s… siempre por debajo de los 60 s del NFR en los primeros intentos
            this.nextAttemptAt = now.plus(Duration.ofSeconds(1L << attempts));
        }
    }

    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now;
        }
    }

    public Long getId() { return id; }
    public AppUser getRecipient() { return recipient; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
    public NotificationStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getSentAt() { return sentAt; }
    public Instant getReadAt() { return readAt; }
    public String getLastError() { return lastError; }
    public boolean isUnread() { return readAt == null; }
}
