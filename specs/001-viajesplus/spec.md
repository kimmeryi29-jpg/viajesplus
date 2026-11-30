# Especificación · ViajesPlus

| Campo | Valor |
|---|---|
| Versión | **1.2** (v1.0 Puerta 1 · v1.0.1 IMP-02 · v1.1 CR-001 · v1.2 historias HU-46 a HU-53 y sitio público) |
| Product Goal | Que ninguna reserva de paquete turístico se gestione por llamada o chat informal: toda solicitud queda registrada, validada contra las reglas de la agencia, decidida por un agente, con hotel y tour asignados, y auditada. |
| Fuente | Excel `ViajesPlus_SCRUMSDD_SPRINT0` (hojas Acta, Historias de Usuario, Lista de productos, Plan de proyecto, Pruebas) |

## 1. Actores (10 roles del sistema)

| Rol | Código | Qué hace | PBI |
|---|---|---|---|
| Cliente | `CLIENTE` | Solicita, consulta y cancela sus reservas | 03, 06, 09 |
| Asesor de viajes | `ASESOR` | Cotiza paquetes y acompaña al cliente | 03, 07 |
| Agente de reservas | `AGENTE` | Confirma o rechaza las reservas | 04 |
| Proveedor de hoteles | `PROVEEDOR_HOTEL` | Confirma disponibilidad y tarifas | 04, 05 |
| Coordinador de tours | `COORDINADOR` | Arma itinerarios y asigna guías y transporte | 05 |
| Guía turístico | `GUIA` | Recibe su grupo y reporta novedades | 08 (extendido) |
| Conductor | `CONDUCTOR` | Recibe la ruta y los horarios asignados | 08 (extendido) |
| Contador | `CONTADOR` | Registra pagos, emite facturas y paga reembolsos | 09 · HU-46 a 48 |
| Gerente | `GERENTE` | Aprueba descuentos, autoriza excepciones, revisa reporte y auditoría | HU-49 a 51 |
| Administrador | `ADMIN` | Gestiona usuarios, roles y catálogo | HU-52, 53 |

## 2. Reglas de negocio

| ID | Regla | Origen |
|---|---|---|
| RN-01 | Total de la cotización = tarifa por persona × número de viajeros (1 a 20). | HU-11, HU-12 |
| RN-02 | Las reservas **PENDIENTE y CONFIRMADA** cuentan para el cupo de la salida. *(v1.0.1: prevalece sobre el glosario, decisión de la PO en IMP-02)* | HU-22 |
| RN-03 | El cupo nunca se supera, ni con solicitudes simultáneas: lo garantiza la base de datos. | HU-09 |
| RN-04 | Solo se confirma una reserva cuya salida está a **5 días o más**. | HU-19 |
| RN-05 | Solo se confirma (y solo se asigna hotel) si un proveedor confirmó disponibilidad para la salida con capacidad suficiente. | HU-20, HU-25 |
| RN-06 | Un guía o un conductor no puede tener dos salidas el mismo día. | HU-27, HU-28 |
| RN-07 | Solo se cancela antes de la fecha de salida. | HU-31, HU-32 |
| RN-08 | *(CR-001)* Reembolso al cancelar una reserva confirmada: 100 % con 15 días o más; 50 % entre 7 y 14; 0 % con menos de 7. Una pendiente se cancela sin reembolso. | HU-33 a HU-36 |

## 3. Requisitos funcionales y criterios de aceptación

### REQ-VIA-001 · Solicitar una reserva (HU-13)
- **AC-001.1** Con paquete, fecha de salida y viajeros válidos, la reserva queda en estado `PENDIENTE` y aparta cupo.

### REQ-VIA-002 · Cotizar (HU-11, HU-12 · RN-01)
- **AC-002.1** Con $1.200.000 por persona y 3 viajeros, el total es $3.600.000.
- **AC-002.2** Con 1 viajero, el total es la tarifa por persona.
- **AC-002.3** Con 0 viajeros o más de 20 responde 422 `DATOS_INVALIDOS`.

### REQ-VIA-003 · Validar datos obligatorios (HU-14)
- **AC-003.1** Sin fecha de salida o con 0 viajeros responde 422 e indica el campo en `errors[].field`.

### REQ-VIA-004 · Cupo (HU-18, HU-22 · RN-02, RN-03)
- **AC-004.1** Sin cupo confirmable responde 422 `CUPO_INSUFICIENTE`.
- **AC-004.2** Con el cupo exacto sí confirma.
- **AC-004.3** *(v1.0.1)* Las `PENDIENTE` también descuentan cupo: una solicitud que no cabe responde `CUPO_INSUFICIENTE`.

### REQ-VIA-005 · Antelación (HU-19 · RN-04)
- **AC-005.1** A 4 días responde 422 `ANTELACION_INSUFICIENTE`.
- **AC-005.2** A 5 días sí confirma.

### REQ-VIA-006 · Disponibilidad del proveedor (HU-20 · RN-05)
- **AC-006.1** Sin disponibilidad confirmada responde 422 `SIN_DISPONIBILIDAD`.
- **AC-006.2** Cuando el proveedor confirma disponibilidad y tarifa, la reserva se puede confirmar.

### REQ-VIA-007 · Confirmar y avisar (HU-16, HU-17, HU-23)
- **AC-007.1** La reserva queda `CONFIRMADA`, el cupo confirmado baja en el número de viajeros y el cliente recibe aviso.
- **AC-007.2** La bandeja del agente muestra solo `PENDIENTE`, de la salida más cercana a la más lejana.

### REQ-VIA-008 · Rechazar con motivo (HU-21)
- **AC-008.1** Sin motivo responde 422 `MOTIVO_REQUERIDO`.
- **AC-008.2** Con motivo queda `RECHAZADA`, libera el cupo apartado y el cliente ve el motivo.

### REQ-VIA-009 · Asignar hotel y tour (HU-24 a HU-30 · RN-05, RN-06)
- **AC-009.1** Solo se asigna hotel a reservas `CONFIRMADA`; una `PENDIENTE` responde 422. Un hotel sin disponibilidad confirmada responde `HOTEL_NO_DISPONIBLE`.
- **AC-009.2** La segunda asignación del mismo guía en la misma fecha responde 422 `CRUCE_GUIA`.
- **AC-009.3** La segunda asignación del mismo conductor en la misma fecha responde 422 `CRUCE_CONDUCTOR`.
- **AC-009.4** El guía y el conductor reciben un aviso con fecha, hora y punto de salida.

### REQ-VIA-010 · Cancelar (HU-31, HU-32 · RN-07) — *modificado por CR-001*
- **AC-010.1** Queda `CANCELADA`, el cupo se recupera y la cancelación se audita.
- **AC-010.2** Con la fecha de salida cumplida responde 422 `SALIDA_CUMPLIDA`.

### REQ-VIA-011 · Auditoría (HU-08)
- **AC-011.1** Crear, confirmar, rechazar y cancelar generan un registro con quién, cuándo, estado anterior y nuevo. Las asignaciones y la disponibilidad también se auditan.

### REQ-VIA-012 · Autenticación y roles (HU-06, HU-07)
- **AC-012.1** Sin credenciales o con credenciales inválidas responde 401.
- **AC-012.2** Un rol sin permiso responde 403 (p. ej., un Cliente que intenta confirmar; un cliente que consulta la reserva de otro).

### REQ-VIA-013 · Reembolso *(ADDED por CR-001)* (HU-33 a HU-36 · RN-08)
- **AC-013.1** A 19 y a 15 días el reembolso es 100 %.
- **AC-013.2** A 14, 10 y 7 días el reembolso es 50 %.
- **AC-013.3** A 6 días el reembolso es 0 % y la reserva igual se cancela.
- **AC-013.4** Se guardan `refund_percent`, `refund_amount` y `cancelled_at` sin perder datos anteriores; el contador los consulta.

### REQ-VIA-014 · Itinerario de la salida *(extendido, PBI-08)* (HU-42, HU-43)
- **AC-014.1** El guía ve itinerario, viajeros y hotel de su salida.
- **AC-014.2** El conductor ve fecha, horario y punto de salida.
- **AC-014.3** Se listan solo las salidas asignadas al usuario.

### REQ-VIA-015 · Acceso a salidas y novedades *(extendido)* (HU-44, HU-45)
- **AC-015.1** La salida de otro guía responde 403.
- **AC-015.2** La novedad queda registrada con fecha y hora, y coordinación recibe aviso.

### REQ-VIA-016 · Pagos (HU-46)
- **AC-016.1** El Contador registra un pago con fecha, valor y medio sobre una reserva `CONFIRMADA`; la reserva muestra pagado y saldo.
- **AC-016.2** Un pago sobre una reserva no confirmada responde 422 `ESTADO_INVALIDO`; uno mayor al saldo responde `PAGO_EXCEDE_SALDO`.

### REQ-VIA-017 · Factura (HU-47)
- **AC-017.1** Con la reserva pagada se emite una factura `FV-nnnnn` asociada a ella y el cliente recibe el aviso; con saldo responde `SALDO_PENDIENTE`; una segunda responde `FACTURA_EXISTENTE`.
- **AC-017.2** La factura la ven el Contador, el Gerente, el Administrador y el cliente dueño; otro cliente recibe 403.

### REQ-VIA-018 · Reembolso pagado (HU-48)
- **AC-018.1** Al cancelar con reembolso > 0 queda `PENDIENTE`; el Contador lo marca `PAGADO` con fecha. Repetirlo responde `REEMBOLSO_NO_PENDIENTE`.

### REQ-VIA-019 · Descuento con aprobación (HU-49)
- **AC-019.1** El Asesor propone de 1 % a 30 % con motivo; sin motivo responde `MOTIVO_REQUERIDO`.
- **AC-019.2** El total solo cambia cuando el Gerente aprueba; la propuesta y la decisión quedan auditadas. No aplica a reservas con pagos.

### REQ-VIA-020 · Excepción de antelación (HU-50)
- **AC-020.1** El Gerente autoriza la excepción con motivo (sin motivo: 422); con ella el agente confirma a menos de 5 días. Queda auditada.

### REQ-VIA-021 · Reporte (HU-51)
- **AC-021.1** Reservas filtrables por estado, destino y mes de salida, con totales por grupo y exportación CSV.

### REQ-VIA-022 · Usuarios y roles (HU-52)
- **AC-022.1** El Administrador crea, edita y cambia el rol de un usuario.
- **AC-022.2** Un usuario desactivado ya no puede iniciar sesión (401).

### REQ-VIA-023 · Catálogo (HU-53)
- **AC-023.1** Un paquete nuevo queda disponible para cotizar; se le programan salidas con fecha, hora, punto de encuentro y cupo.

### REQ-VIA-024 · Sitio público
- **AC-024.1** El inicio, el catálogo y la cotización se ven sin sesión; reservar lleva al ingreso y vuelve al paquete.
- **AC-024.2** Cualquier persona crea su cuenta de Cliente.

## 4. Requisitos no funcionales

| ID | Requisito | Verificación |
|---|---|---|
| NFR-VIA-001 | Cotización con p95 < 300 ms para 500 usuarios concurrentes durante 5 min. | `load/quote.js` (k6) |
| NFR-VIA-002 | Autenticación OIDC con los 10 roles. En S1 se usa un proveedor simulado (usuarios locales) por IMP-01. | perfil `oidc`, `JwtRoleConverter` |
| NFR-VIA-003 | El aviso al cliente llega en menos de 60 s y se reintenta si falla. | `NotificationDispatchTest` |
| NFR-VIA-004 | Logs sin datos personales (Ley 1581 de 2012) y SAST sin hallazgos críticos o altos. | `logsWithoutPersonalData`, CodeQL en CI |

## 5. Estados de la reserva

```
            solicitar               confirmar
  (nueva) ───────────▶ PENDIENTE ─────────────▶ CONFIRMADA
                          │  │                      │
                rechazar  │  │ cancelar             │ cancelar (con reembolso RN-08)
                          ▼  ▼                      ▼
                    RECHAZADA  CANCELADA ◀──────────┘
```

## 6. Fuera de alcance

Pasarela de pago en línea y facturación electrónica ante la DIAN: los pagos se registran manualmente y la factura es un documento interno imprimible.
