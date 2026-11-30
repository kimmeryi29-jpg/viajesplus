package co.viajesplus.domain.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** HU-46: pago registrado por el Contador sobre una reserva confirmada. */
@Entity
@Table(name = "payment")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod method;

    @Column(length = 80)
    private String reference;

    @Column(name = "paid_on", nullable = false)
    private LocalDate paidOn;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "recorded_by_id")
    private AppUser recordedBy;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected Payment() {
    }

    public Payment(Reservation reservation, BigDecimal amount, PaymentMethod method, String reference,
                   LocalDate paidOn, AppUser recordedBy, Instant recordedAt) {
        this.reservation = reservation;
        this.amount = amount;
        this.method = method;
        this.reference = reference;
        this.paidOn = paidOn;
        this.recordedBy = recordedBy;
        this.recordedAt = recordedAt;
    }

    public Long getId() { return id; }
    public Reservation getReservation() { return reservation; }
    public BigDecimal getAmount() { return amount; }
    public PaymentMethod getMethod() { return method; }
    public String getReference() { return reference; }
    public LocalDate getPaidOn() { return paidOn; }
    public AppUser getRecordedBy() { return recordedBy; }
    public Instant getRecordedAt() { return recordedAt; }
}
