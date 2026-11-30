package co.viajesplus.domain.model;

import jakarta.persistence.*;

import java.time.Instant;

/** REQ-VIA-011: quién, cuándo y qué cambió. Nunca guarda datos personales en detail. */
@Entity
@Table(name = "audit_log")
public class AuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id")
    private Long reservationId;

    @Column(name = "entity_type", nullable = false)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(nullable = false)
    private String action;

    @Column(name = "from_status")
    private String fromStatus;

    @Column(name = "to_status")
    private String toStatus;

    @Column(name = "actor_username", nullable = false)
    private String actorUsername;

    @Column(name = "actor_role", nullable = false)
    private String actorRole;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(length = 500)
    private String detail;

    protected AuditEntry() {
    }

    public AuditEntry(Long reservationId, String entityType, Long entityId, String action,
                      String fromStatus, String toStatus, String actorUsername, String actorRole,
                      Instant occurredAt, String detail) {
        this.reservationId = reservationId;
        this.entityType = entityType;
        this.entityId = entityId;
        this.action = action;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.actorUsername = actorUsername;
        this.actorRole = actorRole;
        this.occurredAt = occurredAt;
        this.detail = detail;
    }

    public Long getId() { return id; }
    public Long getReservationId() { return reservationId; }
    public String getEntityType() { return entityType; }
    public Long getEntityId() { return entityId; }
    public String getAction() { return action; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public String getActorUsername() { return actorUsername; }
    public String getActorRole() { return actorRole; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getDetail() { return detail; }
}
