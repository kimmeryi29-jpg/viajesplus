package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.TourIncident;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TourIncidentRepository extends JpaRepository<TourIncident, Long> {

    List<TourIncident> findByDepartureIdOrderByCreatedAtDesc(Long departureId);
}
