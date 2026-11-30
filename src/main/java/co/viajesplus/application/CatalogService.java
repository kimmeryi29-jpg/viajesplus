package co.viajesplus.application;

import co.viajesplus.adapter.persistence.DepartureRepository;
import co.viajesplus.adapter.persistence.TourPackageRepository;
import co.viajesplus.domain.model.Departure;
import co.viajesplus.domain.model.TourPackage;
import co.viajesplus.domain.rules.Quote;
import co.viajesplus.domain.rules.QuoteCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** Catálogo y cotización (HU-11, HU-12, REQ-VIA-002). */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final TourPackageRepository packages;
    private final DepartureRepository departures;
    private final QuoteCalculator quoteCalculator;
    private final Clock clock;

    public CatalogService(TourPackageRepository packages, DepartureRepository departures,
                          QuoteCalculator quoteCalculator, Clock clock) {
        this.packages = packages;
        this.departures = departures;
        this.quoteCalculator = quoteCalculator;
        this.clock = clock;
    }

    public List<TourPackage> packages() {
        return packages.findAllByOrderByPricePerPersonAsc();
    }

    public TourPackage tourPackage(Long id) {
        return packages.findById(id).orElseThrow(() -> new NotFoundException("No existe el paquete " + id + "."));
    }

    public List<Departure> upcomingDepartures(Long packageId) {
        return departures.findByTourPackageIdAndDepartureDateGreaterThanOrderByDepartureDate(packageId, today());
    }

    /** Tablero de la página de inicio: próximas salidas con cupo, de la más cercana a la más lejana. */
    public List<Departure> nextDepartures(int limit) {
        return departures.findByDepartureDateGreaterThanEqualOrderByDepartureDate(today().plusDays(1)).stream()
                .filter(d -> d.getSeatsAvailable() > 0).limit(limit).toList();
    }

    public Quote quote(Long packageId, Integer travelers) {
        return quoteCalculator.quote(tourPackage(packageId).getPricePerPerson(), travelers);
    }

    public int maxTravelers() {
        return quoteCalculator.maxTravelers();
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }
}
