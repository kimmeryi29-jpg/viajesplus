package co.viajesplus.domain.model;

public enum ReservationStatus {
    PENDIENTE("Pendiente"),
    CONFIRMADA("Confirmada"),
    RECHAZADA("Rechazada"),
    CANCELADA("Cancelada");

    private final String label;

    ReservationStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** RN-02: las PENDIENTE y las CONFIRMADA ocupan cupo. */
    public boolean holdsSeats() {
        return this == PENDIENTE || this == CONFIRMADA;
    }
}
