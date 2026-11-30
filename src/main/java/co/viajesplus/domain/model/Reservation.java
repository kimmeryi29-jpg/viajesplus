package co.viajesplus.domain.model;

import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.ErrorCode;
import co.viajesplus.domain.rules.RefundDecision;
import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@DynamicUpdate   // solo escribe columnas cambiadas: no pisa contadores actualizados con UPDATE condicional
@Table(name = "reservation")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 12)
    private String code;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "customer_id")
    private AppUser customer;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "departure_id")
    private Departure departure;

    @Column(nullable = false)
    private int travelers;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReservationStatus status;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "hotel_id")
    private Hotel hotel;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "decided_by_id")
    private AppUser decidedBy;

    // CR-001 (V2)
    @Column(name = "refund_percent", precision = 5, scale = 2)
    private BigDecimal refundPercent;

    @Column(name = "refund_amount", precision = 12, scale = 2)
    private BigDecimal refundAmount;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    // V4 · HU-49 descuento aprobado, HU-50 excepción de antelación, HU-48 reembolso pagado
    @Column(name = "gross_amount", precision = 12, scale = 2)
    private BigDecimal grossAmount;

    @Column(name = "discount_percent", precision = 5, scale = 2)
    private BigDecimal discountPercent;

    @Column(name = "discount_amount", precision = 12, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "advance_waived_reason", length = 500)
    private String advanceWaivedReason;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "advance_waived_by_id")
    private AppUser advanceWaivedBy;

    @Column(name = "advance_waived_at")
    private Instant advanceWaivedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status", length = 12)
    private RefundStatus refundStatus;

    @Column(name = "refund_paid_at")
    private Instant refundPaidAt;

    @Version
    private long version;

    protected Reservation() {
    }

    public Reservation(String code, AppUser customer, Departure departure, int travelers,
                       BigDecimal unitPrice, BigDecimal totalAmount, Instant now) {
        this.code = code;
        this.customer = customer;
        this.departure = departure;
        this.travelers = travelers;
        this.unitPrice = unitPrice;
        this.totalAmount = totalAmount;
        this.grossAmount = totalAmount;
        this.status = ReservationStatus.PENDIENTE;   // AC-001.1
        this.createdAt = now;
    }

    public void confirm(AppUser agent, Instant now) {
        requireStatus(ReservationStatus.PENDIENTE);
        this.status = ReservationStatus.CONFIRMADA;
        this.decidedBy = agent;
        this.decidedAt = now;
    }

    public void reject(AppUser agent, String reason, Instant now) {
        requireStatus(ReservationStatus.PENDIENTE);
        this.status = ReservationStatus.RECHAZADA;
        this.rejectionReason = reason.strip();
        this.decidedBy = agent;
        this.decidedAt = now;
    }

    public void cancel(RefundDecision refund, Instant now) {
        if (!status.holdsSeats()) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO,
                    "Solo se puede cancelar una reserva pendiente o confirmada; esta está " + status.label().toLowerCase() + ".");
        }
        this.status = ReservationStatus.CANCELADA;
        this.refundPercent = BigDecimal.valueOf(refund.percent());
        this.refundAmount = refund.amount();
        this.refundStatus = refund.amount().signum() > 0 ? RefundStatus.PENDIENTE : RefundStatus.NO_APLICA;
        this.cancelledAt = now;
    }

    /** HU-48: el Contador marca el reembolso como pagado. */
    public void markRefundPaid(Instant now) {
        if (refundStatus != RefundStatus.PENDIENTE) {
            throw new BusinessRuleException(ErrorCode.REEMBOLSO_NO_PENDIENTE,
                    "El reembolso de " + code + " no está pendiente de pago.");
        }
        this.refundStatus = RefundStatus.PAGADO;
        this.refundPaidAt = now;
    }

    /** HU-49: aplica un descuento aprobado por el Gerente sobre el total bruto. */
    public void applyDiscount(BigDecimal percent) {
        BigDecimal gross = getGrossAmount();
        BigDecimal discount = gross.multiply(percent).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
        this.grossAmount = gross;
        this.discountPercent = percent;
        this.discountAmount = discount;
        this.totalAmount = gross.subtract(discount);
    }

    /** HU-50: excepción de antelación autorizada por el Gerente, con motivo. */
    public void waiveAdvance(String reason, AppUser manager, Instant now) {
        if (status != ReservationStatus.PENDIENTE) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO,
                    "Solo se autoriza una excepción sobre reservas pendientes; " + code + " está " + status.label().toLowerCase() + ".");
        }
        this.advanceWaivedReason = reason.strip();
        this.advanceWaivedBy = manager;
        this.advanceWaivedAt = now;
    }

    public boolean isAdvanceWaived() {
        return advanceWaivedAt != null;
    }

    public void assignHotel(Hotel hotel) {
        if (status != ReservationStatus.CONFIRMADA) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO,
                    "Solo se asigna hotel a reservas confirmadas; esta está " + status.label().toLowerCase() + ".");
        }
        this.hotel = hotel;
    }

    private void requireStatus(ReservationStatus expected) {
        if (status != expected) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO,
                    "La reserva " + code + " ya está " + status.label().toLowerCase() + ".");
        }
    }

    public boolean belongsTo(AppUser user) {
        return customer.getId().equals(user.getId());
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public AppUser getCustomer() { return customer; }
    public Departure getDeparture() { return departure; }
    public int getTravelers() { return travelers; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public ReservationStatus getStatus() { return status; }
    public String getRejectionReason() { return rejectionReason; }
    public Hotel getHotel() { return hotel; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public AppUser getDecidedBy() { return decidedBy; }
    public BigDecimal getRefundPercent() { return refundPercent; }
    public BigDecimal getRefundAmount() { return refundAmount; }
    public Instant getCancelledAt() { return cancelledAt; }
    public BigDecimal getGrossAmount() { return grossAmount != null ? grossAmount : totalAmount; }
    public BigDecimal getDiscountPercent() { return discountPercent; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public String getAdvanceWaivedReason() { return advanceWaivedReason; }
    public AppUser getAdvanceWaivedBy() { return advanceWaivedBy; }
    public Instant getAdvanceWaivedAt() { return advanceWaivedAt; }
    public RefundStatus getRefundStatus() { return refundStatus; }
    public Instant getRefundPaidAt() { return refundPaidAt; }
    public boolean hasDiscount() { return discountAmount != null && discountAmount.signum() > 0; }
}
