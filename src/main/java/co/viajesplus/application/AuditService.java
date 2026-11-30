package co.viajesplus.application;

import co.viajesplus.adapter.persistence.AuditEntryRepository;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.AuditEntry;
import co.viajesplus.domain.model.Reservation;
import co.viajesplus.domain.model.ReservationStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * T005 · REQ-VIA-011 · AC-011.1. Se ejecuta dentro de la misma transacción del cambio:
 * si el cambio se revierte, la auditoría también; si la auditoría falla, el cambio no se guarda.
 * El detalle nunca lleva datos personales (Ley 1581).
 */
@Service
public class AuditService {

    private final AuditEntryRepository entries;
    private final Clock clock;

    public AuditService(AuditEntryRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void reservationChanged(Reservation reservation, String action, ReservationStatus from,
                                   ReservationStatus to, AppUser actor, String detail) {
        entries.save(new AuditEntry(reservation.getId(), "RESERVA", reservation.getId(), action,
                from == null ? null : from.name(), to == null ? null : to.name(),
                actor.getUsername(), actor.getRole().name(), clock.instant(), detail));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void entityChanged(String entityType, Long entityId, String action, AppUser actor, String detail) {
        entries.save(new AuditEntry(null, entityType, entityId, action, null, null,
                actor.getUsername(), actor.getRole().name(), clock.instant(), detail));
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> forReservation(Long reservationId) {
        return entries.findByReservationIdOrderByOccurredAtAscIdAsc(reservationId);
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> recent(int limit) {
        return entries.findAllByOrderByOccurredAtDescIdDesc(PageRequest.of(0, limit));
    }
}
