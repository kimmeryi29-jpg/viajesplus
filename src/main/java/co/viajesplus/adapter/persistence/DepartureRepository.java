package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Departure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DepartureRepository extends JpaRepository<Departure, Long> {

    List<Departure> findByTourPackageIdAndDepartureDateGreaterThanOrderByDepartureDate(Long packageId, LocalDate after);

    Optional<Departure> findByTourPackageIdAndDepartureDate(Long packageId, LocalDate date);

    List<Departure> findByDepartureDateGreaterThanEqualOrderByDepartureDate(LocalDate from);

    List<Departure> findByDepartureDateGreaterThanEqualAndTourPackageDestinationInOrderByDepartureDate(
            LocalDate from, List<String> destinations);

    List<Departure> findByGuideOrderByDepartureDate(AppUser guide);

    List<Departure> findByDriverOrderByDepartureDate(AppUser driver);

    boolean existsByGuideAndDepartureDateAndIdNot(AppUser guide, LocalDate date, Long id);

    boolean existsByDriverAndDepartureDateAndIdNot(AppUser driver, LocalDate date, Long id);

    /**
     * RN-02/RN-03: aparta plazas solo si caben. Es una sola sentencia, así que dos
     * solicitudes simultáneas por la última plaza no pueden pasar las dos (HU-09).
     * @return 1 si apartó, 0 si no había cupo.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Departure d set d.seatsHeld = d.seatsHeld + :n " +
           "where d.id = :id and d.seatsHeld + :n <= d.capacity")
    int holdSeats(@Param("id") Long id, @Param("n") int n);

    /** Confirma plazas solo si el cupo confirmado no supera la capacidad (AC-004.1/004.2). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Departure d set d.seatsConfirmed = d.seatsConfirmed + :n " +
           "where d.id = :id and d.seatsConfirmed + :n <= d.capacity")
    int confirmSeats(@Param("id") Long id, @Param("n") int n);

    /** Libera plazas al rechazar o cancelar. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Departure d set d.seatsHeld = d.seatsHeld - :held, " +
           "d.seatsConfirmed = d.seatsConfirmed - :confirmed where d.id = :id")
    int releaseSeats(@Param("id") Long id, @Param("held") int held, @Param("confirmed") int confirmed);
}
