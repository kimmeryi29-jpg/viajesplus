# ADR-005 · Reembolso en la reserva con NUMERIC (CR-001)

**Estado:** aceptada (Puerta del delta, D14)

## Decisión
- El porcentaje y el monto del reembolso se guardan en la misma fila de la reserva (`refund_percent NUMERIC(5,2)`,
  `refund_amount NUMERIC(12,2)`, `cancelled_at`) con la migración V2, que solo agrega columnas.
- El cálculo vive en `RefundPolicy` (dominio puro) y se redondea a 2 decimales con HALF_UP.
- No se crea una tabla de pagos: pagar el reembolso es HU-48 (backlog futuro).

## Consecuencias
El Contador consulta el reembolso sin cálculos manuales. Cuando exista el módulo de pagos, el reembolso podrá
pasar de pendiente a pagado sin migrar estos datos.
