package co.viajesplus.config;

import co.viajesplus.adapter.persistence.AppUserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.net.URI;

/**
 * T004 · REQ-VIA-012 · NFR-VIA-002.
 * <ul>
 *   <li>/api/** — sin sesión; Basic en dev (IMP-01, OIDC simulado) o JWT del tenant OIDC con el perfil oidc.</li>
 *   <li>resto — aplicación web con inicio de sesión por formulario y CSRF.</li>
 * </ul>
 * La autorización por rol se declara en cada endpoint con @PreAuthorize.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain apiChain(HttpSecurity http, ObjectMapper mapper,
                                 @Value("${viajesplus.security.oidc.enabled:false}") boolean oidc,
                                 @Value("${viajesplus.security.oidc.roles-claim:roles}") String rolesClaim) throws Exception {
        AuthenticationEntryPoint unauthorized = (req, res, ex) ->
                writeProblem(res, mapper, HttpStatus.UNAUTHORIZED, "No autenticado",
                        "Envía credenciales válidas de ViajesPlus.", req.getRequestURI());
        AccessDeniedHandler forbidden = (req, res, ex) ->
                writeProblem(res, mapper, HttpStatus.FORBIDDEN, "Sin permiso",
                        "Tu rol no permite esta operación.", req.getRequestURI());

        http.securityMatcher("/api/**")
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden));
        if (oidc) {
            http.oauth2ResourceServer(o -> o
                    .jwt(j -> j.jwtAuthenticationConverter(new JwtRoleConverter(rolesClaim)))
                    .authenticationEntryPoint(unauthorized));
        } else {
            http.httpBasic(b -> b.authenticationEntryPoint(unauthorized));
        }
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain webChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/login", "/registro", "/css/**", "/js/**", "/fonts/**", "/img/**", "/favicon.svg",
                                "/error", "/actuator/health", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // Sitio público: inicio y catálogo con cotización; reservar exige sesión
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/", "/paquetes", "/paquetes/{id}").permitAll()
                        .anyRequest().authenticated())
                .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/panel").permitAll())
                .logout(l -> l.logoutSuccessUrl("/?salida").permitAll())
                .exceptionHandling(e -> e.accessDeniedPage("/sin-permiso"));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(AppUserRepository users) {
        return username -> users.findByUsername(username)
                .map(u -> User.withUsername(u.getUsername())
                        .password(u.getPasswordHash())
                        .roles(u.getRole().name())
                        .disabled(!u.isActive())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario o contraseña incorrectos"));
    }

    private static void writeProblem(HttpServletResponse res, ObjectMapper mapper, HttpStatus status,
                                     String title, String detail, String path) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(path));
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        mapper.writeValue(res.getOutputStream(), problem);
    }
}
