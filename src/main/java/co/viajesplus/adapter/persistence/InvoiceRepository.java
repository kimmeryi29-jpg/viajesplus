package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByReservationId(Long reservationId);

    Optional<Invoice> findByNumber(String number);

    List<Invoice> findAllByOrderByIssuedAtDesc();
}
