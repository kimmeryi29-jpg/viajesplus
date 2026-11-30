package co.viajesplus.application;

import co.viajesplus.adapter.persistence.DepartureRepository;
import co.viajesplus.adapter.persistence.HotelAvailabilityRepository;
import co.viajesplus.adapter.persistence.ReservationRepository;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Departure;
import co.viajesplus.domain.model.Reservation;
import co.viajesplus.domain.model.ReservationStatus;
import co.viajesplus.domain.rules.AdvancePolicy;
import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * T010 · Caso de uso DecideReservation (PBI-04, HU-16..23).
 * Orden de las validaciones al confirmar: estado → antelación (RN-04) → disponibilidad del
 * proveedor (RN-05) → cupo (RN-02/RN-03). El cupo va al final porque es la única que escribe.
 */
@Service
public class DecisionService {

    private final ReservationRepository reservations;
    private final DepartureRepository departures;
    private final HotelAvailabilityRepository availability;
    private final AdvancePolicy advancePolicy;
    private final AuditService audit;
    private final NotificationService notifications;
    private final Clock clock;

    public DecisionService(ReservationRepository reservations, DepartureRepository departures,
                           HotelAvailabilityRepository availability, AdvancePolicy advancePolicy,
                           AuditService audit, NotificationService notifications, Clock clock) {
        this.reservations = reservations;
        this.departures = departures;
        this.availability = availability;
        this.advancePolicy = advancePolicy;
        this.audit = audit;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** HU-16: solo PENDIENTE, de la salida más cercana a la más lejana. */
    @Transactional(readOnly = true)
    public List<Reservation> pendingInbox() {
        return reservations.findByStatusOrderByDeparture(ReservationStatus.PENDIENTE);
    }

    /** Ayuda para la bandeja: ¿pasaría hoy cada regla? (no escribe nada). */
    @Transactional(readOnly = true)
    public Readiness readiness(Reservation r) {
        Departure d = r.getDeparture();
        long days = AdvancePolicy.daysUntil(LocalDate.now(clock), d.getDepartureDate());
        return new Readiness(
                r.isAdvanceWaived() ? days >= 1 : advancePolicy.allowsConfirmation(LocalDate.now(clock), d.getDepartureDate()),
                availability.existsConfirmedFor(d.getId(), r.getTravelers()),
                d.getSeatsConfirmed() + r.getTravelers() <= d.getCapacity(),
                days,
                d.getCapacity() - d.getSeatsConfirmed(),
                r.isAdvanceWaived());
    }

    public record Readiness(boolean advanceOk, boolean hotelOk, boolean seatsOk, long daysUntilDeparture,
                            int seatsLeftToConfirm, boolean waived) {
        public boolean allOk() {
            return advanceOk && hotelOk && seatsOk;
        }
    }

    /** HU-17/18/19/20/22: confirma si cumple las reglas; el cupo confirmado baja en N viajeros. */
    @Transactional
    public Reservation confirm(String code, AppUser agent) {
        Reservation r = find(code);
        if (r.getStatus() != ReservationStatus.PENDIENTE) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO,
                    "La reserva " + code + " ya está " + r.getStatus().label().toLowerCase() + ".");
        }
        Departure d = r.getDeparture();
        if (r.isAdvanceWaived()) {
            // HU-50: el Gerente autorizó la excepción; aun así la salida debe ser futura
            if (!d.getDepartureDate().isAfter(LocalDate.now(clock))) {
                throw new BusinessRuleException(ErrorCode.ANTELACION_INSUFICIENTE, "La salida ya llegó; no se puede confirmar.");
            }
        } else {
            advancePolicy.checkConfirmation(LocalDate.now(clock), d.getDepartureDate());
        }

        if (!availability.existsConfirmedFor(d.getId(), r.getTravelers())) {
            throw new BusinessRuleException(ErrorCode.SIN_DISPONIBILIDAD,
                    "Ningún hotel confirmó habitaciones para " + r.getTravelers()
                            + " huéspedes en esta salida. Pide al proveedor que informe su disponibilidad.");
        }

        Long reservationId = r.getId();
        if (departures.confirmSeats(d.getId(), r.getTravelers()) == 0) {
            Departure fresh = departures.findById(d.getId()).orElseThrow();
            throw new BusinessRuleException(ErrorCode.CUPO_INSUFICIENTE,
                    "Quedan " + (fresh.getCapacity() - fresh.getSeatsConfirmed()) + " plazas por confirmar y la reserva pide "
                            + r.getTravelers() + ".");
        }

        Reservation fresh = reservations.findById(reservationId).orElseThrow();
        fresh.confirm(agent, clock.instant());
        // @Version: si otro agente confirmó la misma reserva a la vez, este guardado falla y todo se revierte
        reservations.saveAndFlush(fresh);

        audit.reservationChanged(fresh, "CONFIRMAR", ReservationStatus.PENDIENTE, ReservationStatus.CONFIRMADA,
                agent, fresh.getTravelers() + " plazas confirmadas");
        notifications.enqueue(fresh.getCustomer(), "Tu reserva " + fresh.getCode() + " está confirmada",
                fresh.getDeparture().getTourPackage().getName() + ". Salida el "
                        + Formats.longDate(fresh.getDeparture().getDepartureDate()) + " a las "
                        + fresh.getDeparture().getDepartureTime() + " desde " + fresh.getDeparture().getMeetingPoint()
                        + ". Total: " + Formats.money(fresh.getTotalAmount()) + ".");
        return fresh;
    }

    /** HU-21: sin motivo responde 422; con motivo queda RECHAZADA y libera el cupo apartado. */
    @Transactional
    public Reservation reject(String code, String reason, AppUser agent) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException(ErrorCode.MOTIVO_REQUERIDO, "Escribe el motivo del rechazo para el cliente.",
                    List.of(new BusinessRuleException.FieldViolation("reason", "Escribe el motivo del rechazo.")));
        }
        if (reason.strip().length() > 500) {
            throw BusinessRuleException.invalidField("reason", "El motivo admite hasta 500 caracteres.");
        }
        Reservation r = find(code);
        if (r.getStatus() != ReservationStatus.PENDIENTE) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO,
                    "La reserva " + code + " ya está " + r.getStatus().label().toLowerCase() + ".");
        }
        Long reservationId = r.getId();
        departures.releaseSeats(r.getDeparture().getId(), r.getTravelers(), 0);

        Reservation fresh = reservations.findById(reservationId).orElseThrow();
        fresh.reject(agent, reason, clock.instant());
        reservations.saveAndFlush(fresh);

        // El motivo puede contener datos del cliente: se guarda en la reserva, no en la auditoría
        audit.reservationChanged(fresh, "RECHAZAR", ReservationStatus.PENDIENTE, ReservationStatus.RECHAZADA,
                agent, "motivo registrado en la reserva");
        notifications.enqueue(fresh.getCustomer(), "Tu reserva " + fresh.getCode() + " no fue aprobada",
                "Motivo: " + fresh.getRejectionReason() + " El cupo quedó libre; puedes solicitar otra fecha.");
        return fresh;
    }

    private Reservation find(String code) {
        return reservations.findByCode(code)
                .orElseThrow(() -> new NotFoundException("No existe la reserva " + code + "."));
    }
}
