package co.viajesplus.domain.model;

/** HU-48: estado del pago del reembolso. */
public enum RefundStatus {
    PENDIENTE("Por pagar"),
    PAGADO("Pagado"),
    NO_APLICA("No aplica");

    private final String label;

    RefundStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
