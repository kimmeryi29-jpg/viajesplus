# ADR-003 · Autenticación OIDC con OIDC simulado en S1

**Estado:** aceptada · **Relacionada:** IMP-01, D21

## Contexto
No hubo proveedor OIDC de pruebas en el Sprint 1 (IMP-01).

## Decisión
- Dos cadenas de seguridad: `/api/**` sin sesión y la web con formulario e inicio de sesión.
- Perfil por defecto: usuarios locales con BCrypt (OIDC simulado) y HTTP Basic en la API.
- Perfil `oidc`: la API valida JWT del tenant (`OIDC_ISSUER_URI`). `JwtRoleConverter` mapea el claim `roles`
  (o `realm_access.roles` de Keycloak) a los 10 roles y usa `preferred_username` para enlazar con `app_user`.
- Autorización con `@PreAuthorize` por endpoint y verificación de dueño en los casos de uso (403).

## Consecuencias
El cambio a OIDC real (D21) es de configuración, no de código.
