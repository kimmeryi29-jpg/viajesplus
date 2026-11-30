package co.viajesplus.application;

import co.viajesplus.adapter.persistence.*;
import co.viajesplus.domain.model.*;
import co.viajesplus.domain.rules.BusinessRuleException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * HU5 · PBI-08 (objetivo extendido, T024–T028). REQ-VIA-014 y REQ-VIA-015.
 * El guía y el conductor ven solo las salidas que tienen asignadas.
 */
@Service
public class ItineraryService {

    private final DepartureRepository departures;
    private final ReservationRepository reservations;
    private final TourIncidentRepository incidents;
    private final AppUserRepository users;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Clock clock;

    public ItineraryService(DepartureRepository departures, ReservationRepository reservations,
                            TourIncidentRepository incidents, AppUserRepository users,
                            NotificationService notifications, AuditService audit, Clock clock) {
        this.departures = departures;
        this.reservations = reservations;
        this.incidents = incidents;
        this.users = users;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
    }

    public record Itinerary(Departure departure, List<Reservation> travelers, int travelerCount,
                            List<TourIncident> incidents) {
    }

    @Transactional(readOnly = true)
    public List<Departure> myDepartures(AppUser user) {
        return switch (user.getRole()) {
            case GUIA -> departures.findByGuideOrderByDepartureDate(user);
            case CONDUCTOR -> departures.findByDriverOrderByDepartureDate(user);
            default -> List.of();
        };
    }

    @Transactional(readOnly = true)
    public Itinerary itinerary(Long departureId, AppUser viewer) {
        Departure d = departures.findById(departureId)
                .orElseThrow(() -> new NotFoundException("No existe la salida " + departureId + "."));
        checkAccess(d, viewer);
        List<Reservation> group = reservations.findByDepartureIdAndStatusInOrderByCreatedAt(d.getId(),
                List.of(ReservationStatus.CONFIRMADA));
        int count = group.stream().mapToInt(Reservation::getTravelers).sum();
        return new Itinerary(d, group, count, incidents.findByDepartureIdOrderByCreatedAtDesc(d.getId()));
    }

    /** HU-45: la novedad queda registrada con fecha y hora, y el coordinador recibe aviso. */
    @Transactional
    public TourIncident reportIncident(Long departureId, String message, AppUser guide) {
        Departure d = departures.findById(departureId)
                .orElseThrow(() -> new NotFoundException("No existe la salida " + departureId + "."));
        if (guide.getRole() != Role.GUIA || d.getGuide() == null || !d.getGuide().getId().equals(guide.getId())) {
            throw new AccessDeniedException("Solo el guía asignado puede reportar novedades de esta salida.");
        }
        if (message == null || message.isBlank()) {
            throw BusinessRuleException.invalidField("message", "Describe la novedad.");
        }
        TourIncident incident = incidents.save(new TourIncident(d, guide, message.strip(), clock.instant()));
        audit.entityChanged("SALIDA", d.getId(), "REPORTAR_NOVEDAD", guide, "novedad #" + incident.getId());
        for (AppUser coordinator : users.findByRoleAndActiveTrueOrderByFullName(Role.COORDINADOR)) {
            notifications.enqueue(coordinator, "Novedad en " + d.getTourPackage().getName(),
                    guide.getFullName() + " reportó: " + incident.getMessage());
        }
        return incident;
    }

    private void checkAccess(Departure d, AppUser viewer) {
        boolean allowed = switch (viewer.getRole()) {
            case GUIA -> d.getGuide() != null && d.getGuide().getId().equals(viewer.getId());
            case CONDUCTOR -> d.getDriver() != null && d.getDriver().getId().equals(viewer.getId());
            case COORDINADOR, GERENTE, ADMIN -> true;
            default -> false;
        };
        if (!allowed) {
            throw new AccessDeniedException("Esta salida no está asignada a ti.");   // AC-015.1 → 403
        }
    }
}
