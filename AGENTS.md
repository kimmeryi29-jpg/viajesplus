# Instrucciones para agentes de IA y para el equipo

## Antes de escribir código
1. Lee `constitution.md`, `specs/001-viajesplus/spec.md` y la tarea en `specs/001-viajesplus/tasks.md`.
2. Escribe primero la prueba del criterio de aceptación (debe fallar) y cita el AC en `@DisplayName`.
3. Implementa lo mínimo para que pase; no agregues alcance que no esté en la spec.

## Convenciones
- Reglas puras en `domain.rules`; casos de uso en `application`; nada de lógica de negocio en controladores.
- Una violación de regla se lanza como `BusinessRuleException` con su `ErrorCode`; la API responde 422 con `code`.
- Cambios de esquema solo con una nueva migración Flyway `V{n}__descripcion.sql`; nunca edites una migración aplicada.
- Textos de interfaz en español, en tono directo y en minúscula de oración.
- No escribas datos personales en logs.

## Comandos
```bash
mvn verify                 # compila y ejecuta todas las pruebas
mvn spring-boot:run        # arranca en http://localhost:8080 con datos de demostración
```

## Revisión
Toda salida de IA la revisa otra persona (diff completo y pruebas). Actualiza `docs/traceability.md` en el mismo cambio.
