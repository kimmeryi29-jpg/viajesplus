# Tareas · ViajesPlus (Puerta 3)

Cada tarea cita requisito y criterio. `[P]` = puede ir en paralelo. Responsables y fechas: hoja *Plan de proyecto* del Excel.

| ID | Sprint | PBI | Tarea | Trazabilidad | Depende de | Implementación |
|---|---|---|---|---|---|---|
| T001 | 1 | PBI-02 | Proyecto Spring Boot y CI | Constitución 3 y 7 · ADR-001 | ADR-001 | `pom.xml`, `.github/workflows/ci.yml`, `Dockerfile` |
| T002 | 1 | PBI-02 | PostgreSQL, Flyway, Testcontainers | ADR-001 · ADR-002 | T001 | `application-postgres.yml`, `PostgresMigrationIT` |
| T003 | 1 | PBI-02 | Migración V1 y restricción de cupo | REQ-VIA-004, 011 · RN-03 | T002 | `V1__esquema_base.sql`, `DepartureRepository.holdSeats/confirmSeats` |
| T004 | 1 | PBI-02 | Seguridad OIDC y 10 roles | REQ-VIA-012 · NFR-VIA-002 | T001 | `SecurityConfig`, `JwtRoleConverter`, `Role` |
| T005 | 1 | PBI-02 | AuditService | REQ-VIA-011 · AC-011.1 | T003 | `AuditService` |
| T006 [P] | 1 | PBI-03 | Pruebas de QuoteCalculator (rojo primero) | AC-002.1 a 002.3 | T001 | `QuoteCalculatorTest` |
| T007 | 1 | PBI-03 | Implementar QuoteCalculator | REQ-VIA-002 · RN-01 | T006 | `QuoteCalculator` |
| T008 | 1 | PBI-03 | ReservationService y endpoints | REQ-VIA-001, 003 · AC-001.1, 003.1 | T007, T003, T004 | `ReservationService.request`, `POST /api/v1/reservations`, `GET /packages/{id}/quote` |
| T009 | 2 | PBI-04 | Pruebas de confirmación (14) | AC-004.1–004.3, 005.1–005.2, 006.1–006.2, 007.1–007.2, 008.1–008.2 | T008 | `ReservationApiIT.Decide` |
| T010 | 2 | PBI-04 | Caso de uso DecideReservation | REQ-VIA-004 a 008 · RN-02 a 05 | T009, T003, T005 | `DecisionService` |
| T011 | 2 | PBI-04 | POST confirm/reject y OpenAPI | REQ-VIA-007, 008 | T010, T004 | `ReservationApiController` |
| T012 [P] | 2 | PBI-04 | Notificación al cliente | NFR-VIA-003 · ADR-004 | T010 | `NotificationService`, `MailNotificationSender` |
| T013 | 2 | PBI-05 | Pruebas de asignación y cruces | AC-009.1 a 009.4 | T010 | `ReservationApiIT.Assign` |
| T014 | 2 | PBI-05 | Caso de uso AssignHotelAndTour | REQ-VIA-009 · RN-05, 06 | T013, T005 | `AssignmentService`, `HotelAvailabilityService` |
| T015 | 2 | PBI-05 | Endpoints de asignación y avisos | REQ-VIA-009 · NFR-VIA-003 | T014, T011 | `OperationsApiController`, `CoordinatorWebController` |
| T016 | 3 | PBI-06 | CancelReservation y endpoint | REQ-VIA-010 · AC-010.1, 010.2 · RN-07 | T010, T005 | `ReservationService.cancel` |
| T017 [P] | 3 | PBI-07 | Prueba de carga k6 | NFR-VIA-001 | T008 | `load/quote.js` |
| T018 | 3 | PBI-07 | Matriz de trazabilidad final | 12 de 12 REQ + REQ-VIA-013 · NFR 001–004 | T015, T016, T017, T023 | `docs/traceability.md` |
| T019 | 3 | PBI-09 | Migración V2 (reembolso NUMERIC) | REQ-VIA-013 · ADR-005 · RN-08 | D14, T003 | `V2__reembolso_cr001.sql` |
| T020 [P] | 3 | PBI-09 | Pruebas AC-013.1 a 013.3 (rojo primero) | REQ-VIA-013 | D14 | `RefundPolicyTest`, `ReservationApiIT.Cancel` |
| T021 | 3 | PBI-09 | Calcular reembolso al cancelar | REQ-VIA-010 (mod.) · REQ-VIA-013 | T019, T020 | `RefundPolicy`, `ReservationService.cancel` |
| T022 | 3 | PBI-09 | Endpoint cancelación y reembolso | REQ-VIA-013 | T021 | `POST /reservations/{code}/cancel`, `GET …/cancellation-preview`, `GET /refunds` |
| T023 | 3 | PBI-09 | Trazabilidad del delta | REQ-VIA-010, 013 | T022 | `delta-cr-001.md` fusionado en spec v1.1 |
| T024 [P] | Reserva | PBI-08 | Pruebas AC-014.x y AC-015.1 | AC-014.1–014.3 · AC-015.1 | — | `itineraryOnlyForAssignedGuide` |
| T025 | Reserva | PBI-08 | Consulta TourItineraryQuery | REQ-VIA-014 | T024 | `ItineraryService.itinerary` |
| T026 | Reserva | PBI-08 | GET /tours/{id}/itinerary y OpenAPI | REQ-VIA-014 | T025 | `OperationsApiController` |
| T027 | Reserva | PBI-08 | Autorización por rol | REQ-VIA-015 · REQ-VIA-012 | T026 | `ItineraryService.checkAccess` |
| T028 | Reserva | PBI-08 | Actualizar matriz de trazabilidad | REQ-VIA-014, 015 | T027 | `docs/traceability.md` |

> T024–T028 (HU5) estaban en reserva en el plan comprometido. El código las incluye como objetivo extendido; la PO decide si entran al release.
