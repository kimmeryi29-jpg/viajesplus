# ADR-004 · Avisos con outbox y reintento

**Estado:** aceptada

## Decisión
El aviso se guarda en la tabla `notification` dentro de la misma transacción que la decisión. Un despachador
`@Scheduled` lo entrega cada 2 s; si el canal falla, reintenta a los 2, 4, 8 y 16 s y lo marca `FALLIDA` al quinto intento.
Canal SMTP si existe `spring.mail.host`; si no, la bandeja de avisos de la aplicación.

## Consecuencias
Nunca se envía un aviso de una decisión que se revirtió. La entrega típica es < 5 s (NFR-VIA-003 pide < 60 s).
Los logs solo registran id y estado del aviso (Ley 1581).
