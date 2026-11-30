package co.viajesplus.domain.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDate;
import java.time.LocalTime;

/** Una salida programada de un paquete. Aquí vive el cupo. */
@Entity
@DynamicUpdate   // solo escribe columnas cambiadas: no pisa contadores actualizados con UPDATE condicional
@Table(name = "departure")
public class Departure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "package_id")
    private TourPackage tourPackage;

    @Column(name = "departure_date", nullable = false)
    private LocalDate departureDate;

    @Column(name = "departure_time", nullable = false)
    private LocalTime departureTime;

    @Column(name = "meeting_point", nullable = false)
    private String meetingPoint;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "seats_held", nullable = false)
    private int seatsHeld;

    @Column(name = "seats_confirmed", nullable = false)
    private int seatsConfirmed;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "guide_id")
    private AppUser guide;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "driver_id")
    private AppUser driver;

    @Version
    private long version;

    protected Departure() {
    }

    public Departure(TourPackage tourPackage, LocalDate departureDate, LocalTime departureTime,
                     String meetingPoint, int capacity) {
        this.tourPackage = tourPackage;
        this.departureDate = departureDate;
        this.departureTime = departureTime;
        this.meetingPoint = meetingPoint;
        this.capacity = capacity;
    }

    public Long getId() { return id; }
    public TourPackage getTourPackage() { return tourPackage; }
    public LocalDate getDepartureDate() { return departureDate; }
    public LocalTime getDepartureTime() { return departureTime; }
    public String getMeetingPoint() { return meetingPoint; }
    public int getCapacity() { return capacity; }
    public int getSeatsHeld() { return seatsHeld; }
    public int getSeatsConfirmed() { return seatsConfirmed; }
    public AppUser getGuide() { return guide; }
    public AppUser getDriver() { return driver; }

    /** Plazas que aún se pueden solicitar (RN-02: cuentan PENDIENTE y CONFIRMADA). */
    public int getSeatsAvailable() {
        return Math.max(capacity - seatsHeld, 0);
    }

    public LocalDate getReturnDate() {
        return departureDate.plusDays(Math.max(tourPackage.getDurationDays() - 1, 0));
    }

    public void assignGuide(AppUser guide) { this.guide = guide; }
    public void assignDriver(AppUser driver) { this.driver = driver; }
    public void changeCapacity(int capacity) { this.capacity = capacity; }

    /** HU-53: reprogramar la salida (solo si aún no tiene reservas activas). */
    public void reschedule(LocalDate date, LocalTime time, String meetingPoint) {
        this.departureDate = date;
        this.departureTime = time;
        this.meetingPoint = meetingPoint;
    }
}
