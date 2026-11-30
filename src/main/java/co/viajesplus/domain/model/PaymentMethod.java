package co.viajesplus.domain.model;

/** HU-46: medios de pago que recibe la agencia. */
public enum PaymentMethod {
    EFECTIVO("Efectivo"),
    TRANSFERENCIA("Transferencia bancaria"),
    TARJETA("Tarjeta"),
    PSE("PSE");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
