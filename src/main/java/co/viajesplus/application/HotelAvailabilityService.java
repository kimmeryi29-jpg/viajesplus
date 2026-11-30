package co.viajesplus.application;

import co.viajesplus.adapter.persistence.DepartureRepository;
import co.viajesplus.adapter.persistence.HotelAvailabilityRepository;
import co.viajesplus.adapter.persistence.HotelRepository;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Departure;
import co.viajesplus.domain.model.Hotel;
import co.viajesplus.domain.model.HotelAvailability;
import co.viajesplus.domain.rules.BusinessRuleException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** HU-20 · el proveedor informa disponibilidad y tarifa de su hotel para cada salida. */
@Service
public class HotelAvailabilityService {

    private final HotelRepository hotels;
    private final HotelAvailabilityRepository availability;
    private final DepartureRepository departures;
    private final AuditService audit;
    private final Clock clock;

    public HotelAvailabilityService(HotelRepository hotels, HotelAvailabilityRepository availability,
                                    DepartureRepository departures, AuditService audit, Clock clock) {
        this.hotels = hotels;
        this.availability = availability;
        this.departures = departures;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Hotel> myHotels(AppUser provider) {
        return hotels.findByProviderOrderByName(provider);
    }

    @Transactional(readOnly = true)
    public List<HotelAvailability> myAvailability(AppUser provider) {
        return availability.findByHotelProviderIdOrderByDepartureDepartureDate(provider.getId());
    }

    /** Salidas futuras al destino del hotel, para que el proveedor informe su disponibilidad. */
    @Transactional(readOnly = true)
    public List<Departure> departuresFor(List<Hotel> myHotels) {
        List<String> destinations = myHotels.stream().map(Hotel::getDestination).distinct().toList();
        if (destinations.isEmpty()) {
            return List.of();
        }
        return departures.findByDepartureDateGreaterThanEqualAndTourPackageDestinationInOrderByDepartureDate(
                LocalDate.now(clock), destinations);
    }

    public record ReportCommand(Long hotelId, Long departureId, Integer guestCapacity, BigDecimal ratePerNight,
                                boolean confirmed) {
    }

    @Transactional
    public HotelAvailability report(AppUser provider, ReportCommand cmd) {
        if (cmd.hotelId() == null) throw BusinessRuleException.invalidField("hotelId", "Elige el hotel.");
        if (cmd.departureId() == null) throw BusinessRuleException.invalidField("departureId", "Elige la salida.");
        if (cmd.guestCapacity() == null || cmd.guestCapacity() < 0) {
            throw BusinessRuleException.invalidField("guestCapacity", "Indica cuántos huéspedes puedes recibir (0 o más).");
        }
        if (cmd.ratePerNight() == null || cmd.ratePerNight().signum() < 0) {
            throw BusinessRuleException.invalidField("ratePerNight", "Indica la tarifa por noche.");
        }
        Hotel hotel = hotels.findById(cmd.hotelId())
                .orElseThrow(() -> BusinessRuleException.invalidField("hotelId", "El hotel no existe."));
        if (!hotel.getProvider().getId().equals(provider.getId())) {
            throw new AccessDeniedException("Solo puedes informar la disponibilidad de tus hoteles.");
        }
        Departure departure = departures.findById(cmd.departureId())
                .orElseThrow(() -> BusinessRuleException.invalidField("departureId", "La salida no existe."));
        if (!departure.getTourPackage().getDestination().equals(hotel.getDestination())) {
            throw BusinessRuleException.invalidField("departureId",
                    "Esa salida va a " + departure.getTourPackage().getDestination() + " y tu hotel está en " + hotel.getDestination() + ".");
        }
        HotelAvailability slot = availability.findByHotelIdAndDepartureId(hotel.getId(), departure.getId())
                .orElseGet(() -> new HotelAvailability(hotel, departure));
        if (cmd.guestCapacity() < slot.getGuestsAssigned()) {
            throw BusinessRuleException.invalidField("guestCapacity",
                    "Ya tienes " + slot.getGuestsAssigned() + " huéspedes asignados en esta salida.");
        }
        slot.report(cmd.guestCapacity(), cmd.ratePerNight(), cmd.confirmed(), clock.instant());
        HotelAvailability saved = availability.saveAndFlush(slot);
        audit.entityChanged("DISPONIBILIDAD", saved.getId(), "INFORMAR_DISPONIBILIDAD", provider,
                hotel.getName() + " · salida " + departure.getDepartureDate() + " · " + cmd.guestCapacity()
                        + " huéspedes · " + (cmd.confirmed() ? "confirmada" : "tentativa"));
        return saved;
    }
}
