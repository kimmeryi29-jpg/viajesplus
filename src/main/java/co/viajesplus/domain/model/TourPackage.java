package co.viajesplus.domain.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "tour_package")
public class TourPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String destination;

    @Column(nullable = false, length = 3)
    private String iata;

    @Column(nullable = false)
    private String region;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(name = "price_per_person", nullable = false, precision = 12, scale = 2)
    private BigDecimal pricePerPerson;

    @Column(name = "duration_days", nullable = false)
    private int durationDays;

    /** Una línea por día, separadas por salto de línea. */
    @Column(nullable = false, length = 4000)
    private String itinerary;

    protected TourPackage() {
    }

    public TourPackage(String code, String name, String destination, String iata, String region,
                       String description, BigDecimal pricePerPerson, int durationDays, String itinerary) {
        this.code = code;
        this.name = name;
        this.destination = destination;
        this.iata = iata;
        this.region = region;
        this.description = description;
        this.pricePerPerson = pricePerPerson;
        this.durationDays = durationDays;
        this.itinerary = itinerary;
    }

    /** HU-53: el Administrador actualiza el paquete; la tarifa nueva aplica a las cotizaciones siguientes. */
    public void update(String name, String destination, String iata, String region, String description,
                       BigDecimal pricePerPerson, int durationDays, String itinerary) {
        this.name = name;
        this.destination = destination;
        this.iata = iata;
        this.region = region;
        this.description = description;
        this.pricePerPerson = pricePerPerson;
        this.durationDays = durationDays;
        this.itinerary = itinerary;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDestination() { return destination; }
    public String getIata() { return iata; }
    public String getRegion() { return region; }
    public String getDescription() { return description; }
    public BigDecimal getPricePerPerson() { return pricePerPerson; }
    public int getDurationDays() { return durationDays; }
    public String getItinerary() { return itinerary; }

    public List<String> getItineraryDays() {
        return Arrays.stream(itinerary.split("\\R")).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    public int getNights() {
        return Math.max(durationDays - 1, 0);
    }
}
