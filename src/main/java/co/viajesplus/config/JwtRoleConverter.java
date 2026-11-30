package co.viajesplus.config;

import co.viajesplus.domain.model.Role;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.*;

/**
 * Perfil oidc (D21): traduce los roles del token a los 10 roles de ViajesPlus.
 * Lee el claim configurado (por defecto "roles") o realm_access.roles (Keycloak).
 * El nombre del usuario sale de preferred_username para enlazarlo con app_user.
 */
public class JwtRoleConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final String rolesClaim;

    public JwtRoleConverter(String rolesClaim) {
        this.rolesClaim = rolesClaim;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<String> raw = new HashSet<>();
        Object direct = jwt.getClaims().get(rolesClaim);
        if (direct instanceof Collection<?> c) {
            c.forEach(v -> raw.add(String.valueOf(v)));
        }
        Object realm = jwt.getClaims().get("realm_access");
        if (realm instanceof Map<?, ?> m && m.get("roles") instanceof Collection<?> c) {
            c.forEach(v -> raw.add(String.valueOf(v)));
        }
        List<GrantedAuthority> authorities = new ArrayList<>();
        for (String value : raw) {
            String normalized = value.toUpperCase(Locale.ROOT).replace("ROLE_", "");
            Arrays.stream(Role.values()).filter(r -> r.name().equals(normalized))
                    .findFirst().ifPresent(r -> authorities.add(new SimpleGrantedAuthority(r.authority())));
        }
        String username = Optional.ofNullable(jwt.getClaimAsString("preferred_username")).orElse(jwt.getSubject());
        return new JwtAuthenticationToken(jwt, authorities, username);
    }
}
