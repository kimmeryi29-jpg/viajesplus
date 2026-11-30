package co.viajesplus.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(title = "ViajesPlus API", version = "1.1.0",
                description = "Solicitar, decidir, asignar, cancelar con reembolso y auditar reservas de paquetes turísticos. "
                        + "Errores de negocio: 422 con el campo `code` (CUPO_INSUFICIENTE, ANTELACION_INSUFICIENTE, "
                        + "SIN_DISPONIBILIDAD, MOTIVO_REQUERIDO, SALIDA_CUMPLIDA, CRUCE_GUIA, CRUCE_CONDUCTOR…)."),
        security = {@SecurityRequirement(name = "basic"), @SecurityRequirement(name = "oidc")})
@SecurityScheme(name = "basic", type = SecuritySchemeType.HTTP, scheme = "basic")
@SecurityScheme(name = "oidc", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
