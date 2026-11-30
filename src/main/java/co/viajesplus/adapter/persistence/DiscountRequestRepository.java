package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.DiscountRequest;
import co.viajesplus.domain.model.DiscountStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DiscountRequestRepository extends JpaRepository<DiscountRequest, Long> {

    List<DiscountRequest> findByStatusOrderByRequestedAtAsc(DiscountStatus status);

    List<DiscountRequest> findTop50ByOrderByRequestedAtDesc();

    boolean existsByReservationIdAndStatus(Long reservationId, DiscountStatus status);

    List<DiscountRequest> findByReservationIdOrderByRequestedAtDesc(Long reservationId);
}
