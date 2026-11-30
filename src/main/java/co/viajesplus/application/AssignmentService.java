package co.viajesplus.application;

import co.viajesplus.adapter.persistence.*;
import co.viajesplus.domain.model.*;
import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.ErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** T014 · Caso de uso AssignHotelAndTour (PBI-05, HU-24..30, REQ-VIA-009, RN-05, RN-06). */
@Service
public class AssignmentService {

    private final ReservationRepository reservations;
    private final DepartureRepository departures;
    private final HotelRepository hotels;
    private final HotelAvailabilityRepository availability;
    private final AppUserRepository users;
    private final AuditService audit;
    private final NotificationService notifications;
    private final Clock clock;

    public AssignmentService(ReservationRepository reservations, DepartureRepository departures,
                             HotelRepository hotels, HotelAvailabilityRepository availability,
                             AppUserRepository users, AuditService audit, NotificationService notifications,
                             Clock clock) {
        this.reservations = reservations;
        this.departures = departures;
        this.hotels = hotels;
        this.availability = availability;
        this.users = users;
        this.audit = audit;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Departure> upcomingDepartures() {
        return departures.findByDepartureDateGreaterThanEqualOrderByDepartureDate(LocalDate.now(clock));
    }

    @Transactional(readOnly = true)
    public Departure departure(Long id) {
        return departures.findById(id).orElseThrow(() -> new NotFoundException("No existe la salida " + id + "."));
    }

    @Transactional(readOnly = true)
    public List<Reservation> activeReservations(Long departureId) {
        return reservations.findByDepartureIdAndStatusInOrderByCreatedAt(departureId,
                List.of(ReservationStatus.PENDIENTE, ReservationStatus.CONFIRMADA));
    }

    @Transactional(readOnly = true)
    public List<HotelAvailability> hotelOptions(Long departureId) {
        return availability.findByDepartureIdOrderByRatePerNight(departureId);
    }

    @Transactional(readOnly = true)
    public List<AppUser> guides() {
        return users.findByRoleAndActiveTrueOrderByFullName(Role.GUIA);
    }

    @Transactional(readOnly = true)
    public List<AppUser> drivers() {
        return users.findByRoleAndActiveTrueOrderByFullName(Role.CONDUCTOR);
    }

    /** HU-24/25: solo reservas CONFIRMADA y solo hoteles con disponibilidad confirmada. */
    @Transactional
    public Reservation assignHotel(String code, Long hotelId, AppUser coordinator) {
        Reservation r = reservations.findByCode(code)
                .orElseThrow(() -> new NotFoundException("No existe la reserva " + code + "."));
        if (r.getStatus() != ReservationStatus.CONFIRMADA) {
            throw new BusinessRuleException(ErrorCode.ESTADO_INVALIDO,
                    "Solo se asigna hotel a reservas confirmadas; " + code + " está " + r.getStatus().label().toLowerCase() + ".");
        }
        if (hotelId == null) {
            throw BusinessRuleException.invalidField("hotelId", "Elige un hotel.");
        }
        Hotel hotel = hotels.findById(hotelId)
                .orElseThrow(() -> BusinessRuleException.invalidField("hotelId", "El hotel no existe."));
        Long departureId = r.getDeparture().getId();
        HotelAvailability slot = availability.findByHotelIdAndDepartureId(hotelId, departureId)
                .filter(HotelAvailability::isConfirmed)
                .orElseThrow(() -> new BusinessRuleException(ErrorCode.HOTEL_NO_DISPONIBLE,
                        hotel.getName() + " no ha confirmado disponibilidad para esta salida."));
        if (r.getHotel() != null && r.getHotel().getId().equals(hotelId)) {
            return r;
        }

        Long reservationId = r.getId();
        int travelers = r.getTravelers();
        Hotel previous = r.getHotel();
        if (previous != null) {
            availability.releaseGuests(previous.getId(), departureId, travelers);
        }
        if (availability.assignGuests(slot.getId(), travelers) == 0) {
            throw new BusinessRuleException(ErrorCode.HOTEL_NO_DISPONIBLE,
                    hotel.getName() + " tiene " + slot.getGuestsFree() + " cupos libres y la reserva necesita " + travelers + ".");
        }

        Reservation fresh = reservations.findById(reservationId).orElseThrow();
        fresh.assignHotel(hotel);
        reservations.saveAndFlush(fresh);
        audit.reservationChanged(fresh, "ASIGNAR_HOTEL", ReservationStatus.CONFIRMADA, ReservationStatus.CONFIRMADA,
                coordinator, "hotel " + hotel.getName());
        notifications.enqueue(fresh.getCustomer(), "Tu hotel para " + fresh.getCode(),
                "Te hospedarás en " + hotel.getName() + " (" + hotel.getAddress() + ").");
        notifications.enqueue(hotel.getProvider(), "Nueva reserva en " + hotel.getName(),
                travelers + " huéspedes de la reserva " + fresh.getCode() + ", llegada el "
                        + Formats.longDate(fresh.getDeparture().getDepartureDate()) + ".");
        return fresh;
    }

    /** HU-26..30: guía y conductor de la salida, sin cruces el mismo día, con aviso a cada uno. */
    @Transactional
    public Departure assignCrew(Long departureId, Long guideId, Long driverId, AppUser coordinator) {
        Departure d = departure(departureId);
        if (guideId == null && driverId == null) {
            throw BusinessRuleException.invalidField("guideId", "Elige un guía, un conductor o ambos.");
        }
        AppUser newGuide = null;
        AppUser newDriver = null;

        if (guideId != null) {
            newGuide = userWithRole(guideId, Role.GUIA, "guideId");
            if (departures.existsByGuideAndDepartureDateAndIdNot(newGuide, d.getDepartureDate(), d.getId())) {
                throw new BusinessRuleException(ErrorCode.CRUCE_GUIA,
                        newGuide.getFullName() + " ya tiene otra salida el " + d.getDepartureDate() + ".",
                        List.of(new BusinessRuleException.FieldViolation("guideId", "Ya tiene otra salida ese día.")));
            }
        }
        if (driverId != null) {
            newDriver = userWithRole(driverId, Role.CONDUCTOR, "driverId");
            if (departures.existsByDriverAndDepartureDateAndIdNot(newDriver, d.getDepartureDate(), d.getId())) {
                throw new BusinessRuleException(ErrorCode.CRUCE_CONDUCTOR,
                        newDriver.getFullName() + " ya tiene otra salida el " + d.getDepartureDate() + ".",
                        List.of(new BusinessRuleException.FieldViolation("driverId", "Ya tiene otra salida ese día.")));
            }
        }

        boolean guideChanged = newGuide != null && (d.getGuide() == null || !d.getGuide().getId().equals(newGuide.getId()));
        boolean driverChanged = newDriver != null && (d.getDriver() == null || !d.getDriver().getId().equals(newDriver.getId()));
        if (newGuide != null) d.assignGuide(newGuide);
        if (newDriver != null) d.assignDriver(newDriver);

        try {
            departures.saveAndFlush(d);
        } catch (DataIntegrityViolationException e) {
            // Dos coordinadores asignando a la vez: la restricción única de V1 decide (RN-06)
            throw new BusinessRuleException(newGuide != null ? ErrorCode.CRUCE_GUIA : ErrorCode.CRUCE_CONDUCTOR,
                    "Otra asignación del mismo día se guardó primero. Revisa la agenda y vuelve a intentarlo.");
        }

        String route = d.getTourPackage().getName() + " · " + Formats.longDate(d.getDepartureDate())
                + " a las " + d.getDepartureTime() + " · punto de salida: " + d.getMeetingPoint();
        audit.entityChanged("SALIDA", d.getId(), "ASIGNAR_TOUR", coordinator,
                (d.getGuide() != null ? "guía " + d.getGuide().getUsername() : "sin guía") + " · "
                        + (d.getDriver() != null ? "conductor " + d.getDriver().getUsername() : "sin conductor"));
        if (guideChanged) {
            notifications.enqueue(newGuide, "Te asignamos una salida", route
                    + ". Revisa el itinerario y el grupo en ViajesPlus.");
        }
        if (driverChanged) {
            notifications.enqueue(newDriver, "Ruta y horario asignados", route + ".");
        }
        return d;
    }

    /** Ajuste de cupo (p. ej. cambio de bus). No puede quedar por debajo de lo ya confirmado. */
    @Transactional
    public Departure changeCapacity(Long departureId, Integer capacity, AppUser coordinator) {
        Departure d = departure(departureId);
        if (capacity == null || capacity < 1) {
            throw BusinessRuleException.invalidField("capacity", "El cupo debe ser de al menos 1 plaza.");
        }
        if (capacity < d.getSeatsConfirmed()) {
            throw BusinessRuleException.invalidField("capacity",
                    "Ya hay " + d.getSeatsConfirmed() + " plazas confirmadas; el cupo no puede ser menor.");
        }
        int before = d.getCapacity();
        d.changeCapacity(capacity);
        departures.saveAndFlush(d);
        audit.entityChanged("SALIDA", d.getId(), "AJUSTAR_CUPO", coordinator, "cupo " + before + " → " + capacity);
        return d;
    }

    private AppUser userWithRole(Long id, Role role, String field) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> BusinessRuleException.invalidField(field, "El usuario no existe."));
        if (user.getRole() != role || !user.isActive()) {
            throw new BusinessRuleException(ErrorCode.ROL_INVALIDO, user.getFullName() + " no es " + role.label().toLowerCase() + ".",
                    List.of(new BusinessRuleException.FieldViolation(field, "No tiene el rol " + role.label() + ".")));
        }
        return user;
    }
}
