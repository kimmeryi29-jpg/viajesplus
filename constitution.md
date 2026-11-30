# Constitución de ViajesPlus (Puerta 0)

Principios no negociables. Cambiarlos exige acuerdo del equipo y aprobación de la PO.

1. **La especificación manda.** No se implementa nada sin requisito y criterio de aceptación en `spec.md`.
2. **Pruebas primero.** Las pruebas de una tarea se escriben desde sus criterios y deben fallar antes de implementar.
3. **Java 21 y Spring Boot 3** con paquetes hexagonales (ADR-001). Las reglas de negocio no dependen de frameworks.
4. **Seguridad por rol en cada endpoint.** Ningún endpoint queda sin autorización explícita; el dueño de los datos se verifica en el caso de uso.
5. **Todo cambio de estado se audita** en la misma transacción: quién, cuándo, qué cambió.
6. **La base de datos protege las invariantes** (cupo, cruces de agenda): el código no es la única defensa.
7. **CI en verde** antes de integrar. Nadie aprueba su propio cambio, y quien dirige a la IA no revisa su propio diff.
8. **Ley 1581 de 2012.** Ningún log contiene nombre, correo ni documento de un cliente.
9. **Los cambios de alcance entran como delta** (ADDED / MODIFIED / REMOVED) con su ADR y regresión completa.
