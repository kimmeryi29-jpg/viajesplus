# Delta de especificación · CR-001 Cancelar con reembolso (PBI-09)

Origen: Sprint Review del Sprint 2 (D12). Refinado en D13, estimado en 3 puntos. Aprobado en la Puerta del delta (D14).

## ADDED
- **RN-08** Porcentaje de reembolso según días de antelación: ≥15 → 100 %, 7–14 → 50 %, <7 → 0 %.
- **REQ-VIA-013** con AC-013.1 a AC-013.4.
- Columnas `refund_percent NUMERIC(5,2)`, `refund_amount NUMERIC(12,2)`, `cancelled_at` (migración V2, ADR-005).
- Endpoints `GET /reservations/{code}/cancellation-preview` y `GET /refunds` (Contador).

## MODIFIED
- **REQ-VIA-010** La respuesta de la cancelación incluye `refundPercent` y `refundAmount`. La regla RN-07 no cambia.

## REMOVED
- Nada. Las pruebas de T016 siguen vigentes; la regresión completa debe quedar en verde.

## Impacto
| Artefacto | Cambio |
|---|---|
| Base de datos | V2 solo agrega columnas: sin pérdida de datos |
| Dominio | `RefundPolicy`, `Reservation.cancel(RefundDecision, …)` |
| Web | Vista previa del reembolso antes de cancelar; pantalla del Contador |
| Pruebas | `RefundPolicyTest` (7 bordes) y `ReservationApiIT.Cancel` |
