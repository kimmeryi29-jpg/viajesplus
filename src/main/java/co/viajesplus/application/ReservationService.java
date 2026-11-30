package co.viajesplus.application;

import co.viajesplus.adapter.persistence.DepartureRepository;
import co.viajesplus.adapter.persistence.HotelAvailabilityRepository;
import co.viajesplus.adapter.persistence.ReservationRepository;
import co.viajesplus.adapter.persistence.TourPackageRepository;
import co.viajesplus.domain.model.*;
import co.viajesplus.domain.rules.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Solicitud, consulta y cancelación de reservas.
 * HU-13/14/15 (REQ-VIA-001, 003), HU-31/32 (REQ-VIA-010, RN-07) y CR-001 (REQ-VIA-013, RN-08).
 */
@Service
public class ReservationService {

    /** Roles de la agencia que pueden ver cualquier reserva. */
    private static final Set<Role> STAFF = EnumSet.of(Role.ASESOR, Role.AGENTE, Role.COORDINADOR,
            Role.CONTADOR, Role.GERENTE, Role.ADMIN);
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final ReservationRepository reservations;
    private final DepartureRepository departures;
    private final TourPackageRepository packages;
    private final HotelAvailabilityRepository availability;
    private final QuoteCalculator quoteCalculator;
    private final RefundPolicy refundPolicy;
    private final AuditService audit;
    private final NotificationService notifications;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public ReservationService(ReservationRepository reservations, DepartureRepository departures,
                              TourPackageRepository packages, HotelAvailabilityRepository availability,
                              QuoteCalculator quoteCalculator, RefundPolicy refundPolicy, AuditService audit,
                              NotificationService notifications, Clock clock) {
        this.reservations = reservations;
        this.departures = departures;
        this.packages = packages;
        this.availability = availability;
        this.quoteCalculator = quoteCalculator;
        this.refundPolicy = refundPolicy;
        this.audit = audit;
        this.notifications = notifications;
        this.clock = clock;
    }

    public record RequestCommand(Long packageId, LocalDate departureDate, Integer travelers) {
    }

    /** HU-13: la solicitud válida queda PENDIENTE y aparta cupo (RN-02). */
    @Transactional
    public Reservation request(AppUser customer, RequestCommand cmd) {
        List<BusinessRuleException.FieldViolation> violations = new ArrayList<>();
        if (cmd.packageId() == null) {
            violations.add(new BusinessRuleException.FieldViolation("packageId", "Elige un paquete."));
        }
        if (cmd.departureDate() == null) {
            violations.add(new BusinessRuleException.FieldViolation("departureDate", "Elige la fecha de salida."));
        }
        if (cmd.travelers() == null || cmd.travelers() < 1) {
            violations.add(new BusinessRuleException.FieldViolation("travelers", "Indica al menos 1 viajero."));
        }
        if (!violations.isEmpty()) {
            throw new BusinessRuleException(ErrorCode.DATOS_INVALIDOS, violations.get(0).message(), violations);
        }

        TourPackage tourPackage = packages.findById(cmd.packageId())
                .orElseThrow(() -> BusinessRuleException.invalidField("packageId", "El paquete no existe."));
        Departure departure = departures.findByTourPackageIdAndDepartureDate(tourPackage.getId(), cmd.departureDate())
                .orElseThrow(() -> BusinessRuleException.invalidField("departureDate",
                        "Ese paquete no tiene salida el " + cmd.departureDate() + "."));
        if (!departure.getDepartureDate().isAfter(LocalDate.now(clock))) {
            throw BusinessRuleException.invalidField("departureDate", "Esa salida ya pasó; elige una fecha futura.");
        }

        Quote quote = quoteCalculator.quote(tourPackage.getPricePerPerson(), cmd.travelers());

        if (departures.holdSeats(departure.getId(), quote.travelers()) == 0) {
            Departure fresh = departures.findById(departure.getId()).orElseThrow();
            throw new BusinessRuleException(ErrorCode.CUPO_INSUFICIENTE,
                    "Quedan " + fresh.getSeatsAvailable() + " plazas en la salida del " + fresh.getDepartureDate()
                            + " y pediste " + quote.travelers() + ".");
        }
        Departure fresh = departures.findById(departure.getId()).orElseThrow();

        Reservation reservation = reservations.save(new Reservation(newCode(), customer, fresh,
                quote.travelers(), quote.unitPrice(), quote.total(), clock.instant()));
        audit.reservationChanged(reservation, "CREAR", null, ReservationStatus.PENDIENTE, customer,
                quote.travelers() + " viajeros · total " + Formats.money(quote.total()));
        notifications.enqueue(customer, "Recibimos tu solicitud " + reservation.getCode(),
                "Tu solicitud para " + tourPackage.getName() + " (salida " + Formats.longDate(fresh.getDepartureDate())
                        + ", " + quote.travelers() + " viajeros) quedó pendiente. Un agente de reservas la revisará "
                        + "y te avisaremos por aquí y por correo.");
        return reservation;
    }

    /** HU-15: el cliente ve solo sus reservas. */
    @Transactional(readOnly = true)
    public List<Reservation> mine(AppUser customer) {
        return reservations.findByCustomerIdOrderByCreatedAtDesc(customer.getId());
    }

    /** HU-15: la reserva de otro cliente responde 403. */
    @Transactional(readOnly = true)
    public Reservation get(String code, AppUser viewer) {
        Reservation r = find(code);
        checkCanView(r, viewer);
        return r;
    }

    public void checkCanView(Reservation r, AppUser viewer) {
        boolean owner = viewer.getRole() == Role.CLIENTE && r.belongsTo(viewer);
        if (!owner && !STAFF.contains(viewer.getRole())) {
            throw new AccessDeniedException("Esta reserva no es tuya.");
        }
    }

    /** Vista previa del reembolso antes de que el cliente confirme la cancelación. */
    @Transactional(readOnly = true)
    public RefundDecision previewCancellation(String code, AppUser customer) {
        Reservation r = ownReservation(code, customer);
        return refundPolicy.decide(r.getStatus() == ReservationStatus.CONFIRMADA, r.getTotalAmount(),
                LocalDate.now(clock), r.getDeparture().getDepartureDate());
    }

    /** HU-31..36 · T016 + T021: cancela, libera cupo, calcula el reembolso y audita. */
    @Transactional
    public Reservation cancel(String code, AppUser customer) {
        Reservation r = ownReservation(code, customer);
        ReservationStatus before = r.getStatus();
        if (!before.holdsSeats()) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO,
                    "La reserva " + r.getCode() + " ya está " + before.label().toLowerCase() + ".");
        }
        RefundDecision refund = refundPolicy.decide(before == ReservationStatus.CONFIRMADA, r.getTotalAmount(),
                LocalDate.now(clock), r.getDeparture().getDepartureDate());

        Long reservationId = r.getId();
        Long departureId = r.getDeparture().getId();
        int travelers = r.getTravelers();
        Hotel hotel = r.getHotel();

        departures.releaseSeats(departureId, travelers, before == ReservationStatus.CONFIRMADA ? travelers : 0);
        if (hotel != null) {
            availability.releaseGuests(hotel.getId(), departureId, travelers);
        }

        Reservation fresh = reservations.findById(reservationId).orElseThrow();
        fresh.cancel(refund, clock.instant());
        reservations.saveAndFlush(fresh);

        audit.reservationChanged(fresh, "CANCELAR", before, ReservationStatus.CANCELADA, customer,
                "reembolso " + refund.percent() + "% · " + Formats.money(refund.amount())
                        + " · " + refund.daysBefore() + " días antes de la salida");
        notifications.enqueue(customer, "Cancelaste la reserva " + fresh.getCode(),
                refund.percent() > 0
                        ? "El cupo quedó libre. Te reembolsaremos " + Formats.money(refund.amount()) + " ("
                          + refund.percent() + "% del total)."
                        : "El cupo quedó libre. Por la fecha de cancelación no aplica reembolso.");
        return fresh;
    }

    private Reservation ownReservation(String code, AppUser customer) {
        Reservation r = find(code);
        if (!r.belongsTo(customer)) {
            throw new AccessDeniedException("Solo el cliente dueño de la reserva puede cancelarla.");
        }
        return r;
    }

    Reservation find(String code) {
        return reservations.findByCode(code)
                .orElseThrow(() -> new NotFoundException("No existe la reserva " + code + "."));
    }

    private String newCode() {
        String code;
        do {
            StringBuilder sb = new StringBuilder("VP-");
            for (int i = 0; i < 6; i++) {
                sb.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            code = sb.toString();
        } while (reservations.findByCode(code).isPresent());
        return code;
    }
}
