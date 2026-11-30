package co.viajesplus.domain.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/** HU-49: el Asesor propone un descuento; solo aplica cuando el Gerente lo aprueba. */
@Entity
@Table(name = "discount_request")
public class DiscountRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal percent;

    @Column(nullable = false, length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DiscountStatus status;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "requested_by_id")
    private AppUser requestedBy;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "decided_by_id")
    private AppUser decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_note", length = 500)
    private String decisionNote;

    protected DiscountRequest() {
    }

    public DiscountRequest(Reservation reservation, BigDecimal percent, String reason, AppUser requestedBy, Instant now) {
        this.reservation = reservation;
        this.percent = percent;
        this.reason = reason;
        this.requestedBy = requestedBy;
        this.requestedAt = now;
        this.status = DiscountStatus.PENDIENTE;
    }

    public void decide(boolean approved, String note, AppUser manager, Instant now) {
        this.status = approved ? DiscountStatus.APROBADO : DiscountStatus.RECHAZADO;
        this.decisionNote = note;
        this.decidedBy = manager;
        this.decidedAt = now;
    }

    public Long getId() { return id; }
    public Reservation getReservation() { return reservation; }
    public BigDecimal getPercent() { return percent; }
    public String getReason() { return reason; }
    public DiscountStatus getStatus() { return status; }
    public AppUser getRequestedBy() { return requestedBy; }
    public Instant getRequestedAt() { return requestedAt; }
    public AppUser getDecidedBy() { return decidedBy; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getDecisionNote() { return decisionNote; }
}
