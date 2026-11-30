package co.viajesplus.api;

import co.viajesplus.adapter.persistence.*;
import co.viajesplus.domain.model.*;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicInteger;

/** Datos de prueba aislados: cada prueba crea su propio paquete y salidas. */
public class Fixtures {

    public static final String PASSWORD = "clave-prueba";
    private static final AtomicInteger SEQ = new AtomicInteger();

    private final AppUserRepository users;
    private final TourPackageRepository packages;
    private final DepartureRepository departures;
    private final HotelRepository hotels;
    private final HotelAvailabilityRepository availability;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public Fixtures(AppUserRepository users, TourPackageRepository packages, DepartureRepository departures,
                    HotelRepository hotels, HotelAvailabilityRepository availability, PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.packages = packages;
        this.departures = departures;
        this.hotels = hotels;
        this.availability = availability;
        this.encoder = encoder;
        this.clock = clock;
    }

    public AppUser user(String username, Role role) {
        return users.findByUsername(username).orElseGet(() -> users.save(
                new AppUser(username, encoder.encode(PASSWORD), "Persona " + username, username + "@prueba.co", role)));
    }

    public TourPackage tourPackage(String price) {
        int n = SEQ.incrementAndGet();
        return packages.save(new TourPackage("T-" + n, "Paquete de prueba " + n, "Destino " + n, "TST", "Prueba",
                "Paquete para pruebas", new BigDecimal(price), 4, "Día uno\nDía dos\nDía tres\nDía cuatro"));
    }

    public Departure departure(TourPackage p, int daysFromToday, int capacity) {
        return departures.save(new Departure(p, LocalDate.now(clock).plusDays(daysFromToday), LocalTime.of(6, 0),
                "Aeropuerto El Dorado", capacity));
    }

    /** Hotel con disponibilidad confirmada (o no) para la salida. */
    public Hotel hotelFor(Departure d, int guests, boolean confirmed) {
        AppUser provider = user("proveedor_t", Role.PROVEEDOR_HOTEL);
        Hotel h = hotels.save(new Hotel("Hotel " + SEQ.incrementAndGet(), d.getTourPackage().getDestination(),
                "Calle 1", 3, provider));
        HotelAvailability a = new HotelAvailability(h, d);
        a.report(guests, new BigDecimal("200000"), confirmed, Instant.now(clock));
        availability.save(a);
        return h;
    }
}
