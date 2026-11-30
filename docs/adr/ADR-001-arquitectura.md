# ADR-001 · Spring Boot 3, Java 21 y paquetes hexagonales

**Estado:** aceptada (Puerta 2)

## Contexto
Equipo de dos personas, tres sprints de una semana, web y API sobre las mismas reglas.

## Decisión
Monolito Spring Boot 3.5 / Java 21. Paquetes `domain` (entidades y reglas puras), `application` (casos de uso y
puertos), `adapter` (persistencia, REST, web, notificación) y `config`. Las reglas de negocio que no necesitan
base de datos (`QuoteCalculator`, `AdvancePolicy`, `RefundPolicy`) no dependen de Spring y se prueban sin contexto.

## Consecuencias
- Pragmático: las entidades JPA viven en `domain.model` en lugar de duplicarse en un modelo de persistencia. Se
  acepta el acoplamiento a anotaciones JPA a cambio de la mitad del código.
- Web y API llaman el mismo servicio: una regla se prueba una vez y aplica en las dos.
