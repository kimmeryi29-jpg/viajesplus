# Plan técnico · ViajesPlus (Puerta 2)

## Arquitectura

Monolito Spring Boot con paquetes por capa hexagonal (ADR-001). La web (Thymeleaf) y la API REST son dos
adaptadores de entrada que llaman los **mismos** casos de uso, así que una regla nunca se implementa dos veces.

```
co.viajesplus
├── domain
│   ├── model        Entidades: AppUser, TourPackage, Departure, Hotel, HotelAvailability,
│   │                Reservation, AuditEntry, Notification, TourIncident
│   └── rules        Reglas puras sin Spring: QuoteCalculator (RN-01), AdvancePolicy (RN-04),
│                    RefundPolicy (RN-07, RN-08), ErrorCode, BusinessRuleException
├── application      Casos de uso: CatalogService, ReservationService, DecisionService,
│                    AssignmentService, HotelAvailabilityService, ItineraryService,
│                    AccountingService, AuditService, NotificationService (+ puerto NotificationSender)
├── adapter
│   ├── persistence  Repositorios Spring Data; UPDATE condicionales para el cupo (RN-03)
│   ├── rest         /api/v1/** · DTOs · ApiExceptionHandler (ProblemDetail + code)
│   ├── web          Controladores Thymeleaf por rol
│   └── notification Bandeja en la app y correo SMTP
└── config           Seguridad, reglas como beans, OpenAPI, datos de demostración
```

## Datos (ADR-002)

| Tabla | Propósito | Restricciones clave |
|---|---|---|
| `departure` | Salida de un paquete y su cupo | `seats_confirmed ≤ capacity`, `seats_held ≥ seats_confirmed`, `UNIQUE(guide_id, departure_date)`, `UNIQUE(driver_id, departure_date)` |
| `reservation` | Solicitud y su ciclo de vida | `status IN (…)`, `@Version` para decisiones simultáneas, V2 agrega reembolso |
| `hotel_availability` | Lo que informa el proveedor | `guests_assigned ≤ guest_capacity`, `UNIQUE(hotel_id, departure_id)` |
| `audit_log` | Quién, cuándo, qué | se escribe en la misma transacción del cambio |
| `notification` | Outbox de avisos | estado, intentos, siguiente intento |

**Cupo sin sobreventa.** Apartar y confirmar plazas son sentencias únicas:
`UPDATE departure SET seats_held = seats_held + :n WHERE id = :id AND seats_held + :n <= capacity`.
Si devuelve 0 filas, no había cupo. Dos solicitudes simultáneas por la última plaza no pueden pasar las dos.

## Contrato (openapi)

Generado desde el código en `/v3/api-docs` y navegable en `/swagger-ui.html`. Resumen en `openapi.yaml`.
Errores: `application/problem+json` con `code` y `errors[].field`.

## Seguridad (ADR-003)

- `/api/**`: sin sesión. Perfil `dev`: Basic con usuarios locales (OIDC simulado, IMP-01). Perfil `oidc`: JWT del tenant.
- Web: formulario de ingreso con CSRF. Autorización por rol con `@PreAuthorize` en cada endpoint y verificación de dueño en los casos de uso.

## Avisos (ADR-004)

Outbox en la misma transacción + despachador cada 2 s con reintento exponencial (2, 4, 8, 16 s; 5 intentos).
Canal: correo si hay `spring.mail.host`; si no, bandeja de avisos de la aplicación.

## Pruebas

| Nivel | Qué | Dónde |
|---|---|---|
| Unidad | Reglas RN-01, RN-04, RN-07, RN-08 y reintentos | `src/test/java/.../domain`, `application` |
| Aceptación API | Un caso por AC, 401/403/422, concurrencia, auditoría, Ley 1581 | `ReservationApiIT` |
| Web | Cada pantalla de cada rol renderiza | `WebPagesIT` |
| Integración BD | Migraciones sobre PostgreSQL real | `PostgresMigrationIT` (Testcontainers) |
| Carga | p95 < 300 ms | `load/quote.js` |
