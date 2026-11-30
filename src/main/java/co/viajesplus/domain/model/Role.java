package co.viajesplus.domain.model;

/** Los 10 roles del sistema (usuarios de la API), distintos de los roles Scrum. */
public enum Role {
    CLIENTE("Cliente"),
    ASESOR("Asesor de viajes"),
    AGENTE("Agente de reservas"),
    PROVEEDOR_HOTEL("Proveedor de hoteles"),
    COORDINADOR("Coordinador de tours"),
    GUIA("Guía turístico"),
    CONDUCTOR("Conductor"),
    CONTADOR("Contador"),
    GERENTE("Gerente"),
    ADMIN("Administrador");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public String authority() {
        return "ROLE_" + name();
    }
}
