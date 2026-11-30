package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.AuditEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {

    List<AuditEntry> findByReservationIdOrderByOccurredAtAscIdAsc(Long reservationId);

    List<AuditEntry> findAllByOrderByOccurredAtDescIdDesc(Pageable pageable);
}
