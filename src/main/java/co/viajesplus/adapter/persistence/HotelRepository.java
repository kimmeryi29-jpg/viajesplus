package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Hotel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HotelRepository extends JpaRepository<Hotel, Long> {

    List<Hotel> findByProviderOrderByName(AppUser provider);
}
