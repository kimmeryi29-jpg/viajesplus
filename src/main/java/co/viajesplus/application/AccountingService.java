package co.viajesplus.application;

import co.viajesplus.adapter.persistence.InvoiceRepository;
import co.viajesplus.adapter.persistence.PaymentRepository;
import co.viajesplus.adapter.persistence.ReservationRepository;
import co.viajesplus.domain.model.*;
import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Contador: HU-36 (reembolsos registrados), HU-46 (pagos), HU-47 (facturas) y HU-48 (reembolso pagado).
 */
@Service
public class AccountingService {

    private final ReservationRepository reservations;
    private final PaymentRepository payments;
    private final InvoiceRepository invoices;
    private final AuditService audit;
    private final NotificationService notifications;
    private final Clock clock;

    public AccountingService(ReservationRepository reservations, PaymentRepository payments, InvoiceRepository invoices,
                             AuditService audit, NotificationService notifications, Clock clock) {
        this.reservations = reservations;
        this.payments = payments;
        this.invoices = invoices;
        this.audit = audit;
        this.notifications = notifications;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ consultas

    @Transactional(readOnly = true)
    public List<Reservation> cancellations() {
        return reservations.findByStatusOrderByCancelledAtDesc(ReservationStatus.CANCELADA);
    }

    public BigDecimal totalRefunds(List<Reservation> cancellations) {
        return cancellations.stream().map(Reservation::getRefundAmount)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal pendingRefunds(List<Reservation> cancellations) {
        return cancellations.stream().filter(r -> r.getRefundStatus() == RefundStatus.PENDIENTE)
                .map(Reservation::getRefundAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Reservas confirmadas con lo pagado, el saldo y su factura, para la cartera del Contador. */
    @Transactional(readOnly = true)
    public List<Account> accounts() {
        return reservations.findByStatusInOrderByCreatedAtDesc(List.of(ReservationStatus.CONFIRMADA)).stream()
                .map(this::account).toList();
    }

    @Transactional(readOnly = true)
    public Account account(Reservation r) {
        BigDecimal paid = payments.totalPaid(r.getId());
        return new Account(r, paid, r.getTotalAmount().subtract(paid),
                payments.findByReservationIdOrderByPaidOnAscIdAsc(r.getId()),
                invoices.findByReservationId(r.getId()).orElse(null));
    }

    public record Account(Reservation reservation, BigDecimal paid, BigDecimal balance, List<Payment> payments,
                          Invoice invoice) {
        public boolean fullyPaid() {
            return balance.signum() <= 0;
        }
    }

    @Transactional(readOnly = true)
    public List<Invoice> invoices() {
        return invoices.findAllByOrderByIssuedAtDesc();
    }

    @Transactional(readOnly = true)
    public Optional<Invoice> invoiceFor(Reservation r) {
        return invoices.findByReservationId(r.getId());
    }

    @Transactional(readOnly = true)
    public Invoice invoice(String number) {
        return invoices.findByNumber(number).orElseThrow(() -> new NotFoundException("No existe la factura " + number + "."));
    }

    // ------------------------------------------------------------------ HU-46 pagos

    public record PaymentCommand(BigDecimal amount, PaymentMethod method, String reference, LocalDate paidOn) {
    }

    @Transactional
    public Payment recordPayment(String code, PaymentCommand cmd, AppUser accountant) {
        Reservation r = find(code);
        if (r.getStatus() != ReservationStatus.CONFIRMADA) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO,
                    "Solo se registran pagos de reservas confirmadas; " + code + " está " + r.getStatus().label().toLowerCase() + ".");
        }
        if (cmd.amount() == null || cmd.amount().signum() <= 0) {
            throw BusinessRuleException.invalidField("amount", "Indica el valor del pago.");
        }
        if (cmd.method() == null) {
            throw BusinessRuleException.invalidField("method", "Elige el medio de pago.");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate paidOn = cmd.paidOn() == null ? today : cmd.paidOn();
        if (paidOn.isAfter(today)) {
            throw BusinessRuleException.invalidField("paidOn", "La fecha del pago no puede ser futura.");
        }
        BigDecimal balance = r.getTotalAmount().subtract(payments.totalPaid(r.getId()));
        if (cmd.amount().compareTo(balance) > 0) {
            throw new BusinessRuleException(ErrorCode.PAGO_EXCEDE_SALDO,
                    "El saldo de " + code + " es " + Formats.money(balance) + "; el pago no puede ser mayor.",
                    List.of(new BusinessRuleException.FieldViolation("amount", "Máximo " + Formats.money(balance) + ".")));
        }
        String reference = cmd.reference() == null || cmd.reference().isBlank() ? null : cmd.reference().strip();
        Payment p = payments.save(new Payment(r, cmd.amount(), cmd.method(), reference, paidOn, accountant, clock.instant()));
        BigDecimal newBalance = balance.subtract(cmd.amount());
        audit.reservationChanged(r, "REGISTRAR_PAGO", r.getStatus(), r.getStatus(), accountant,
                Formats.money(cmd.amount()) + " · " + cmd.method().label() + " · saldo " + Formats.money(newBalance));
        notifications.enqueue(r.getCustomer(), "Recibimos tu pago de " + r.getCode(),
                "Registramos " + Formats.money(cmd.amount()) + " por " + cmd.method().label().toLowerCase() + ". "
                        + (newBalance.signum() == 0 ? "Tu reserva quedó pagada." : "Saldo pendiente: " + Formats.money(newBalance) + "."));
        return p;
    }

    // ------------------------------------------------------------------ HU-47 factura

    @Transactional
    public Invoice issueInvoice(String code, AppUser accountant) {
        Reservation r = find(code);
        if (r.getStatus() != ReservationStatus.CONFIRMADA) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO, "Solo se factura una reserva confirmada y pagada.");
        }
        if (invoices.findByReservationId(r.getId()).isPresent()) {
            throw new BusinessRuleException(ErrorCode.FACTURA_EXISTENTE, code + " ya tiene factura.");
        }
        BigDecimal balance = r.getTotalAmount().subtract(payments.totalPaid(r.getId()));
        if (balance.signum() > 0) {
            throw new BusinessRuleException(ErrorCode.SALDO_PENDIENTE,
                    "Falta " + Formats.money(balance) + " por pagar; la factura se emite con la reserva pagada.");
        }
        String number = String.format("FV-%05d", invoices.count() + 1);
        Departure d = r.getDeparture();
        String description = d.getTourPackage().getName() + ", salida " + d.getDepartureDate() + ", "
                + r.getTravelers() + (r.getTravelers() == 1 ? " viajero" : " viajeros");
        Invoice invoice = invoices.save(new Invoice(number, r, description, accountant, clock.instant()));
        audit.reservationChanged(r, "EMITIR_FACTURA", r.getStatus(), r.getStatus(), accountant, "factura " + number);
        notifications.enqueue(r.getCustomer(), "Tu factura " + number,
                "Emitimos la factura " + number + " de la reserva " + r.getCode() + " por " + Formats.money(r.getTotalAmount())
                        + ". Puedes verla e imprimirla desde Mis reservas.");
        return invoice;
    }

    // ------------------------------------------------------------------ HU-48 reembolso pagado

    @Transactional
    public Reservation markRefundPaid(String code, AppUser accountant) {
        Reservation r = find(code);
        r.markRefundPaid(clock.instant());
        reservations.saveAndFlush(r);
        audit.reservationChanged(r, "PAGAR_REEMBOLSO", r.getStatus(), r.getStatus(), accountant,
                "reembolso " + Formats.money(r.getRefundAmount()) + " pagado");
        notifications.enqueue(r.getCustomer(), "Pagamos tu reembolso de " + r.getCode(),
                "Te transferimos " + Formats.money(r.getRefundAmount()) + " por la cancelación de " + r.getCode() + ".");
        return r;
    }

    private Reservation find(String code) {
        return reservations.findByCode(code).orElseThrow(() -> new NotFoundException("No existe la reserva " + code + "."));
    }
}
