package co.viajesplus.application;

import co.viajesplus.adapter.persistence.AppUserRepository;
import co.viajesplus.domain.model.AppUser;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Resuelve el usuario de la agencia a partir de la sesión web, Basic o el token OIDC. */
@Component
public class CurrentUserProvider {

    private final AppUserRepository users;

    public CurrentUserProvider(AppUserRepository users) {
        this.users = users;
    }

    public AppUser require() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null) {
            throw new InsufficientAuthenticationException("Inicia sesión para continuar.");
        }
        return users.findByUsername(auth.getName())
                .filter(AppUser::isActive)
                .orElseThrow(() -> new InsufficientAuthenticationException("El usuario no está activo en ViajesPlus."));
    }
}
