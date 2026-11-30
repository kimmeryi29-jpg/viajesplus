# ViajesPlus 1.1.0 · Notas de versión (D17)

## Qué incluye
- **Sprint 1:** inicio de sesión con 10 roles, auditoría, cotización y solicitud de reservas (PBI-02, PBI-03).
- **Sprint 2:** bandeja del agente; confirmar con reglas de cupo, antelación y disponibilidad; rechazar con motivo;
  avisos al cliente; disponibilidad del proveedor; asignación de hotel, guía y conductor sin cruces (PBI-04, PBI-05).
- **Sprint 3:** cancelación (PBI-06) con reembolso por CR-001 (PBI-09); prueba de carga y trazabilidad (PBI-07).
- **Extendido:** itinerario y novedades para guía y conductor (PBI-08), sujeto a la decisión de la PO.

## Migraciones
V1 esquema base · V2 columnas de reembolso (solo agrega) · V3 novedades de la salida.

## Plan de retroceso
1. Desplegar la imagen 1.0.x anterior. V2 y V3 solo agregan columnas y una tabla, así que la 1.0.x sigue funcionando sobre el esquema nuevo.
2. Si hubiera que retirar el esquema: `DROP TABLE tour_incident; ALTER TABLE reservation DROP COLUMN refund_percent, DROP COLUMN refund_amount, DROP COLUMN cancelled_at;` y borrar las filas 2 y 3 de `flyway_schema_history`.
3. Verificar `/actuator/health` y el caso de prueba 4 del Plan de pruebas.
