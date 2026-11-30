package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.Reservation;
import co.viajesplus.domain.model.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    Optional<Reservation> findByCode(String code);

    List<Reservation> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    /** HU-16: bandeja del agente, de la salida más cercana a la más lejana. */
    @Query("select r from Reservation r where r.status = :status " +
           "order by r.departure.departureDate asc, r.createdAt asc")
    List<Reservation> findByStatusOrderByDeparture(@Param("status") ReservationStatus status);

    List<Reservation> findByDepartureIdAndStatusInOrderByCreatedAt(Long departureId, Collection<ReservationStatus> statuses);

    List<Reservation> findByStatusOrderByCancelledAtDesc(ReservationStatus status);

    long countByStatus(ReservationStatus status);

    List<Reservation> findByStatusInOrderByCreatedAtDesc(Collection<ReservationStatus> statuses);

    List<Reservation> findAllByOrderByCreatedAtDesc();
}
