package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.HotelAvailability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface HotelAvailabilityRepository extends JpaRepository<HotelAvailability, Long> {

    Optional<HotelAvailability> findByHotelIdAndDepartureId(Long hotelId, Long departureId);

    List<HotelAvailability> findByDepartureIdOrderByRatePerNight(Long departureId);

    List<HotelAvailability> findByHotelProviderIdOrderByDepartureDepartureDate(Long providerId);

    /** RN-05: hay al menos un hotel con disponibilidad confirmada para N huéspedes. */
    @Query("select case when count(a) > 0 then true else false end from HotelAvailability a " +
           "where a.departure.id = :departureId and a.confirmed = true " +
           "and a.guestCapacity - a.guestsAssigned >= :guests")
    boolean existsConfirmedFor(@Param("departureId") Long departureId, @Param("guests") int guests);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update HotelAvailability a set a.guestsAssigned = a.guestsAssigned + :n " +
           "where a.id = :id and a.confirmed = true and a.guestsAssigned + :n <= a.guestCapacity")
    int assignGuests(@Param("id") Long id, @Param("n") int n);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update HotelAvailability a set a.guestsAssigned = a.guestsAssigned - :n " +
           "where a.hotel.id = :hotelId and a.departure.id = :departureId and a.guestsAssigned >= :n")
    int releaseGuests(@Param("hotelId") Long hotelId, @Param("departureId") Long departureId, @Param("n") int n);
}
