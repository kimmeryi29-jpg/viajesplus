package co.viajesplus.domain.model;

import jakarta.persistence.*;

@Entity
@Table(name = "hotel")
public class Hotel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String destination;

    @Column(nullable = false)
    private String address;

    @Column(nullable = false)
    private int stars;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "provider_id")
    private AppUser provider;

    protected Hotel() {
    }

    public Hotel(String name, String destination, String address, int stars, AppUser provider) {
        this.name = name;
        this.destination = destination;
        this.address = address;
        this.stars = stars;
        this.provider = provider;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDestination() { return destination; }
    public String getAddress() { return address; }
    public int getStars() { return stars; }
    public AppUser getProvider() { return provider; }
}
