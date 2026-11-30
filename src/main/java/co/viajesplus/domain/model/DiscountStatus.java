package co.viajesplus.domain.model;

public enum DiscountStatus {
    PENDIENTE("Por aprobar"),
    APROBADO("Aprobado"),
    RECHAZADO("Rechazado");

    private final String label;

    DiscountStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
