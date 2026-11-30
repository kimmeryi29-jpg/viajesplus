package co.viajesplus.domain.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;

import java.math.BigDecimal;
import java.time.Instant;

/** Disponibilidad y tarifa que informa el proveedor para una salida (HU-20, RN-05). */
@Entity
@DynamicUpdate   // solo escribe columnas cambiadas: no pisa contadores actualizados con UPDATE condicional
@Table(name = "hotel_availability")
public class HotelAvailability {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "hotel_id")
    private Hotel hotel;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "departure_id")
    private Departure departure;

    @Column(name = "guest_capacity", nullable = false)
    private int guestCapacity;

    @Column(name = "guests_assigned", nullable = false)
    private int guestsAssigned;

    @Column(name = "rate_per_night", nullable = false, precision = 12, scale = 2)
    private BigDecimal ratePerNight;

    @Column(nullable = false)
    private boolean confirmed;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected HotelAvailability() {
    }

    public HotelAvailability(Hotel hotel, Departure departure) {
        this.hotel = hotel;
        this.departure = departure;
    }

    public void report(int guestCapacity, BigDecimal ratePerNight, boolean confirmed, Instant now) {
        this.guestCapacity = guestCapacity;
        this.ratePerNight = ratePerNight;
        this.confirmed = confirmed;
        this.updatedAt = now;
    }

    public int getGuestsFree() {
        return Math.max(guestCapacity - guestsAssigned, 0);
    }

    public boolean canHost(int travelers) {
        return confirmed && getGuestsFree() >= travelers;
    }

    public Long getId() { return id; }
    public Hotel getHotel() { return hotel; }
    public Departure getDeparture() { return departure; }
    public int getGuestCapacity() { return guestCapacity; }
    public int getGuestsAssigned() { return guestsAssigned; }
    public BigDecimal getRatePerNight() { return ratePerNight; }
    public boolean isConfirmed() { return confirmed; }
    public Instant getUpdatedAt() { return updatedAt; }
}
