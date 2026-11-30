package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByReservationIdOrderByPaidOnAscIdAsc(Long reservationId);

    @Query("select sum(p.amount) from Payment p where p.reservation.id = :reservationId")
    BigDecimal sumPaid(@Param("reservationId") Long reservationId);

    default BigDecimal totalPaid(Long reservationId) {
        BigDecimal paid = sumPaid(reservationId);
        return paid == null ? BigDecimal.ZERO : paid;
    }

    boolean existsByReservationId(Long reservationId);

    List<Payment> findTop50ByOrderByRecordedAtDesc();
}
