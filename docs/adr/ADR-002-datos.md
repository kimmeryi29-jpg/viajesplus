# ADR-002 · PostgreSQL, Flyway y el cupo en la base de datos

**Estado:** aceptada (Puerta 2)

## Contexto
HU-09 exige que dos confirmaciones simultáneas por la última plaza no se guarden ambas.

## Decisión
- PostgreSQL en pruebas y producción; H2 en modo PostgreSQL para desarrollo local y pruebas rápidas.
- Flyway es dueño del esquema (`ddl-auto: none`). V1 base, V2 CR-001, V3 HU5.
- El cupo se modifica solo con `UPDATE … WHERE seats + n <= capacity` y se respalda con restricciones `CHECK`.
- Cruces de guía y conductor respaldados con `UNIQUE(guide_id, departure_date)` y `UNIQUE(driver_id, departure_date)`.
- `@Version` en la reserva para decisiones simultáneas sobre la misma reserva; `@DynamicUpdate` para no pisar contadores.

## Consecuencias
La garantía no depende de bloqueos en memoria ni de una sola instancia de la aplicación.
