# ViajesPlus

Sistema web con API para **solicitar, aprobar, asignar, cancelar y auditar reservas de paquetes turísticos**
en una agencia de viajes. Proyecto de Desarrollo de Aplicaciones Empresariales con Scrum + SDD.

- **Stack:** Java 21 · Spring Boot 3.5 · Spring Security · Spring Data JPA · Flyway · PostgreSQL / H2 · Thymeleaf · springdoc-openapi
- **Fuente de verdad del alcance:** el Excel del proyecto (53 historias, PBI-01 a PBI-09, tareas T001–T028)

**App publicada:** <https://viajesplus.onrender.com> · **Swagger:** <https://viajesplus.onrender.com/swagger-ui.html>
(plan gratis: la primera visita puede tardar unos 50 segundos mientras la app despierta)

## Capturas de la app

| Inicio | Paquetes |
|---|---|
| ![Inicio con las próximas salidas desde Bogotá](docs/capturas/inicio.png) | ![Catálogo de paquetes con precio por persona](docs/capturas/paquetes.png) |
| **Mis reservas (cliente)** | **Reservas por decidir (agente)** |
| ![Reservas del cliente como pases de abordar](docs/capturas/mis-reservas.png) | ![Bandeja del agente con las reglas de confirmación](docs/capturas/bandeja-agente.png) |
| **Próximas salidas (coordinador)** | **Reporte de reservas (gerente)** |
| ![Salidas con ocupación, guía y conductor](docs/capturas/coordinador.png) | ![Reporte por estado, destino y mes con exportación a CSV](docs/capturas/reporte-gerente.png) |
| **API en Swagger** | |
| ![Swagger UI de la API de ViajesPlus](docs/capturas/swagger.png) | |

## Arquitectura

Monolito Spring Boot con paquetes hexagonales (ADR-001): `domain` (reglas del negocio sin Spring), `application` (casos de uso),
`adapter` (web con Thymeleaf, API REST, persistencia JPA y avisos) y `config` (seguridad, OpenAPI y datos de demostración).
Las reglas viven en el dominio y se prueban sin base de datos. Por ejemplo, el reembolso al cancelar (CR-001, RN-08):

```java
public static int percentFor(long daysBefore) {
    if (daysBefore >= FULL_REFUND_FROM_DAYS) {   // 15 días o más antes de la salida
        return 100;
    }
    if (daysBefore >= HALF_REFUND_FROM_DAYS) {   // entre 7 y 14 días
        return 50;
    }
    return 0;                                    // menos de 7 días
}
```

`src/main/java/co/viajesplus/domain/rules/RefundPolicy.java` · el mismo patrón siguen la antelación mínima
(`AdvancePolicy`, RN-04) y la cotización (`QuoteCalculator`).

## Arrancar en 1 minuto

Requisitos: **JDK 21** y **Maven 3.9+** (o abrir la carpeta en IntelliJ IDEA, que trae Maven).

```bash
mvn spring-boot:run
```

Abre <http://localhost:8080>. La página de inicio es pública: muestra las próximas salidas y el catálogo, y cualquiera
cotiza sin cuenta. Para reservar pide ingresar o crear una cuenta de Cliente. Arranca con H2 en memoria y datos de
demostración (fechas calculadas desde hoy).

| Usuario | Rol | Para probar |
|---|---|---|
| `cliente` | Cliente | Cotizar, solicitar, ver y cancelar sus reservas |
| `cliente2` | Cliente | Otro cliente (403 al ver reservas ajenas) |
| `asesor` | Asesor de viajes | Cotizar y proponer descuentos |
| `agente` | Agente de reservas | Bandeja: confirmar, rechazar o pedir excepción |
| `proveedor`, `proveedor2` | Proveedor de hoteles | Informar disponibilidad y tarifas |
| `coordinador` | Coordinador de tours | Hotel por reserva, guía y conductor, cupo |
| `guia`, `guia2` | Guía turístico | Itinerario, grupo y novedades |
| `conductor`, `conductor2` | Conductor | Ruta y horario |
| `contador` | Contador | Cartera y pagos, facturas, reembolsos |
| `gerente` | Gerente | Reporte con CSV, aprobar descuentos, autorizar excepciones, auditoría |
| `admin` | Administrador | Crear, editar y desactivar usuarios; catálogo de paquetes y salidas |

Contraseña de todos: **`viajes2026`**

### Guion de demo (D11)
1. `cliente` → Paquetes → Cartagena → 3 viajeros = **$3.600.000** → elegir fecha → Solicitar (queda *Pendiente*).
2. `agente` → la bandeja muestra en rojo qué regla fallaría. Intentar confirmar la de Eje Cafetero (a 3 días)
   → `ANTELACION_INSUFICIENTE`; la de Leticia → `SIN_DISPONIBILIDAD`; confirmar la de Cartagena.
3. `agente` → Rechazar sin motivo → `MOTIVO_REQUERIDO`; con motivo → *Rechazada*.
4. `coordinador` → Salidas → asignar a `guia` en una salida del mismo día que otra suya → `CRUCE_GUIA`.
5. `cliente` → Mis reservas → Cancelar: ve el reembolso antes de confirmar (100 / 50 / 0 %).
6. `contador` → Cartera: registrar un pago a la reserva de Cartagena y, con San Andrés ya pagada, ver su factura FV-00001.
   Reembolsos: marcar pagado el del 50 %.
7. `asesor` propone un descuento → `gerente` lo aprueba en Descuentos y el total baja.
8. `gerente` → Excepciones: autorizar la de Eje Cafetero → `agente` ya la puede confirmar.
9. `gerente` → Reporte: filtrar por estado, destino y mes; Exportar CSV.
10. `admin` → Usuarios: crear uno y desactivarlo (ya no puede ingresar). Catálogo: crear un paquete y programarle una salida.

## Con PostgreSQL

```bash
docker compose up --build          # PostgreSQL 16 + la app en :8080
```

O contra una base existente: `SPRING_PROFILES_ACTIVE=postgres DB_URL=jdbc:postgresql://… DB_USER=… DB_PASSWORD=… mvn spring-boot:run`

## API

Swagger UI: <https://viajesplus.onrender.com/swagger-ui.html> (en local: <http://localhost:8080/swagger-ui.html>) · contrato: `specs/001-viajesplus/openapi.yaml`

```bash
# Cotizar Cartagena (paquete 1, $1.200.000) para 3 viajeros → total 3600000 (AC-002.1)
curl -u cliente:viajes2026 "http://localhost:8080/api/v1/packages/1/quote?travelers=3"

# Ver las fechas de salida disponibles y solicitar una
curl -u cliente:viajes2026 http://localhost:8080/api/v1/packages/1
curl -u cliente:viajes2026 -H "Content-Type: application/json" \
     -d '{"packageId":1,"departureDate":"AAAA-MM-DD","travelers":3}' \
     http://localhost:8080/api/v1/reservations

# Confirmar como agente
curl -u agente:viajes2026 -X POST http://localhost:8080/api/v1/reservations/VP-XXXXXX/confirm
```

Errores: `401` sin credenciales, `403` sin permiso, `422` regla de negocio con `code`:

```json
{ "status": 422, "title": "La salida está a menos de 5 días", "code": "ANTELACION_INSUFICIENTE",
  "detail": "La salida es en 3 días; para confirmar se necesitan 5 o más." }
```

## Pruebas

```bash
mvn verify
```

| Suite | Qué cubre |
|---|---|
| `QuoteCalculatorTest`, `AdvancePolicyTest`, `RefundPolicyTest` | RN-01, RN-04, RN-07, RN-08 con todos los bordes del Excel (19/15/14/10/7/6 días) |
| `ReservationApiIT` | Un caso por criterio de aceptación: 401/403/422, cupo exacto, concurrencia por la última plaza, cruces, reembolsos, auditoría, logs sin datos personales |
| `ManagementApiIT` | HU-46 a HU-53: pagos, factura, reembolso pagado, descuento con aprobación, excepción, reporte, usuarios, catálogo |
| `WebPagesIT` | Sitio público y registro; todas las pantallas de los 10 roles renderizan con los datos de demostración |
| `NotificationDispatchTest` | Aviso < 60 s y reintentos |
| `PostgresMigrationIT` | Migraciones sobre PostgreSQL real (se omite si no hay Docker) |
| `load/quote.js` | k6: p95 < 300 ms con 500 usuarios (NFR-VIA-001) |

> **Sobre la prueba de carga:** con HTTP Basic cada petición verifica BCrypt, que cuesta decenas de milisegundos
> por diseño. Para medir NFR-VIA-001 ejecútala con el perfil `oidc` (token JWT), que es el escenario de producción.

## Mapa Excel → código

| PBI | Sprint | Historias | Dónde está |
|---|---|---|---|
| PBI-01 Especificación | PRE | HU-01 a HU-05 | `constitution.md`, `AGENTS.md`, `specs/001-viajesplus/` (spec, plan, tasks, openapi), `docs/adr/` |
| PBI-02 Esqueleto | 1 | HU-06 a HU-10 | `SecurityConfig`, `Role`, `AuditService`, `V1__esquema_base.sql`, CI |
| PBI-03 HU1 Solicitud | 1 | HU-11 a HU-15 | `QuoteCalculator`, `ReservationService.request`, `/paquetes`, `/mis-reservas` |
| PBI-04 HU2 Decisión | 2 | HU-16 a HU-23 | `DecisionService`, `/agente/bandeja`, `NotificationService`, `/proveedor/disponibilidad` |
| PBI-05 HU3 Asignación | 2 | HU-24 a HU-30 | `AssignmentService`, `/coordinador/salidas` |
| PBI-06 HU4 Cancelación | 3 | HU-31, HU-32 | `ReservationService.cancel` |
| PBI-09 CR-001 Reembolso | 3 | HU-33 a HU-37 | `RefundPolicy`, `V2__reembolso_cr001.sql`, `/contador/reembolsos`, `delta-cr-001.md`, ADR-005 |
| PBI-07 Calidad | 3 | HU-38 a HU-41 | `load/quote.js`, `docs/traceability.md`, CodeQL, prueba de logs |
| PBI-08 HU5 Itinerario *(extendido)* | Reserva | HU-42 a HU-45 | `ItineraryService`, `/ruta`, `V3__novedades_salida.sql` |
| Pagos y facturación | — | HU-46 a HU-48 | `AccountingService`, `/contador/pagos`, `/contador/facturas`, `/facturas/{n}`, `V4__pagos_descuentos_admin.sql` |
| Gestión gerencial | — | HU-49 a HU-51 | `ManagementService`, `/asesor/descuentos`, `/gerente/descuentos`, `/gerente/excepciones`, `/gerente/reporte` |
| Administración | — | HU-52, HU-53 | `AdminService`, `/admin/usuarios`, `/admin/catalogo` |
| Sitio público | — | — | `/` (inicio), `/registro`, `/paquetes` sin sesión |

## Perfiles

| Perfil | Base de datos | Autenticación |
|---|---|---|
| `dev` (por defecto) | H2 en memoria | Usuarios locales (OIDC simulado, IMP-01) |
| `postgres` | PostgreSQL | Usuarios locales |
| `oidc` (se suma a otro) | — | La API acepta JWT de `OIDC_ISSUER_URI` (D21) |

Correo real: define `spring.mail.host` (y usuario/clave). Sin eso, los avisos llegan a la campana de la aplicación.

## Diseño

La interfaz usa el lenguaje de la papelería de viaje: cada reserva es un **pase de abordar** (BOG → CTG con talón
perforado) y la bandeja del agente es un tablero de salidas. Una sola familia tipográfica (Archivo, servida desde la
app) en tres anchos: ancha para títulos, condensada para códigos y fechas, normal para leer. Turquesa Caribe para
acciones y amarillo de pase solo para lo pendiente.

## Publicar en Render

1. Sube este proyecto a un repositorio de GitHub.
2. En <https://dashboard.render.com>: **New → Blueprint**, elige el repositorio y confirma.
   `render.yaml` crea la app (Docker, plan gratis) y una base PostgreSQL gratis, y las conecta.
3. La primera construcción tarda 5–10 minutos. La URL de este proyecto es <https://viajesplus.onrender.com>.

En el plan gratis la app se duerme tras 15 minutos sin uso; la primera visita después tarda unos 50 segundos en despertar.
La base PostgreSQL gratis de Render vence a los 30 días.
