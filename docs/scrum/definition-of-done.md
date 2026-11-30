# Definition of Done (12 condiciones)

1. Cumple todos sus criterios de aceptación.
2. Las pruebas se escribieron desde los criterios y pasan.
3. La regresión completa pasa en CI.
4. Otra persona revisó el diff completo (incluido el generado con IA).
5. El endpoint tiene autorización por rol explícita.
6. Los cambios de estado quedan auditados.
7. Los errores de negocio responden 422 con `code`, documentados en el contrato.
8. Cambios de esquema en una nueva migración Flyway.
9. Sin datos personales en logs.
10. La matriz de trazabilidad está actualizada.
11. Se desplegó en el entorno de pruebas.
12. La PO lo vio funcionar en la Review.
