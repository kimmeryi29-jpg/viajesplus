package co.viajesplus.domain.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/** HU-47: factura de una reserva pagada. Copia los datos del cliente al momento de emitirla. */
@Entity
@Table(name = "invoice")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String number;

    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @Column(name = "customer_name", nullable = false)
    private String customerName;

    @Column(name = "customer_email", nullable = false)
    private String customerEmail;

    @Column(nullable = false, length = 300)
    private String description;

    @Column(name = "gross_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal grossAmount;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "issued_by_id")
    private AppUser issuedBy;

    protected Invoice() {
    }

    public Invoice(String number, Reservation reservation, String description, AppUser issuedBy, Instant issuedAt) {
        this.number = number;
        this.reservation = reservation;
        this.customerName = reservation.getCustomer().getFullName();
        this.customerEmail = reservation.getCustomer().getEmail();
        this.description = description;
        this.grossAmount = reservation.getGrossAmount();
        this.discountAmount = reservation.getDiscountAmount() == null ? BigDecimal.ZERO : reservation.getDiscountAmount();
        this.totalAmount = reservation.getTotalAmount();
        this.issuedBy = issuedBy;
        this.issuedAt = issuedAt;
    }

    public Long getId() { return id; }
    public String getNumber() { return number; }
    public Reservation getReservation() { return reservation; }
    public String getCustomerName() { return customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public String getDescription() { return description; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public Instant getIssuedAt() { return issuedAt; }
    public AppUser getIssuedBy() { return issuedBy; }
}
