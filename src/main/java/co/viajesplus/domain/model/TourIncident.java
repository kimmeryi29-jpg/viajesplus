package co.viajesplus.domain.model;

import jakarta.persistence.*;

import java.time.Instant;

/** HU-45 (extendido): novedad reportada por el guía durante la salida. */
@Entity
@Table(name = "tour_incident")
public class TourIncident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "departure_id")
    private Departure departure;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "author_id")
    private AppUser author;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TourIncident() {
    }

    public TourIncident(Departure departure, AppUser author, String message, Instant createdAt) {
        this.departure = departure;
        this.author = author;
        this.message = message;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Departure getDeparture() { return departure; }
    public AppUser getAuthor() { return author; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}
