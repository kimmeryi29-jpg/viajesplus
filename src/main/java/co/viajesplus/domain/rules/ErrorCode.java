package co.viajesplus.domain.rules;

/** Códigos de error del contrato (openapi). Todos responden 422 salvo que se indique. */
public enum ErrorCode {
    DATOS_INVALIDOS("Faltan datos o tienen un formato inválido"),
    CUPO_INSUFICIENTE("No hay plazas suficientes en la salida"),
    ANTELACION_INSUFICIENTE("La salida está a menos de 5 días"),
    SIN_DISPONIBILIDAD("Ningún hotel ha confirmado disponibilidad para la salida"),
    MOTIVO_REQUERIDO("El rechazo necesita un motivo"),
    ESTADO_INVALIDO("La reserva no está en el estado que requiere la operación"),
    SALIDA_CUMPLIDA("La fecha de salida ya llegó"),
    HOTEL_NO_DISPONIBLE("El hotel no tiene disponibilidad confirmada para la salida"),
    CRUCE_GUIA("El guía ya tiene otra salida ese día"),
    CRUCE_CONDUCTOR("El conductor ya tiene otra salida ese día"),
    ROL_INVALIDO("El usuario no tiene el rol requerido para la asignación"),
    PAGO_EXCEDE_SALDO("El pago supera el saldo de la reserva"),
    SALDO_PENDIENTE("La reserva aún tiene saldo por pagar"),
    FACTURA_EXISTENTE("La reserva ya tiene factura"),
    REEMBOLSO_NO_PENDIENTE("El reembolso no está pendiente de pago"),
    DESCUENTO_INVALIDO("El descuento no se puede aplicar a esta reserva"),
    USUARIO_EXISTENTE("Ya existe un usuario con ese nombre"),
    CODIGO_EXISTENTE("Ya existe un paquete con ese código"),
    SALIDA_CON_RESERVAS("La salida tiene reservas activas");

    private final String title;

    ErrorCode(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
