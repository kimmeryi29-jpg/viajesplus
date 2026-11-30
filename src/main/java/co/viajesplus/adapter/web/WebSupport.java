package co.viajesplus.adapter.web;

import co.viajesplus.application.CurrentUserProvider;
import co.viajesplus.application.NotFoundException;
import co.viajesplus.application.NotificationService;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.rules.BusinessRuleException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Datos comunes del layout (usuario, avisos sin leer) y páginas de error de la web. */
@ControllerAdvice(basePackageClasses = WebSupport.class)
public class WebSupport {

    private final CurrentUserProvider currentUser;
    private final NotificationService notifications;

    public WebSupport(CurrentUserProvider currentUser, NotificationService notifications) {
        this.currentUser = currentUser;
        this.notifications = notifications;
    }

    @ModelAttribute
    public void layout(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            AppUser me = currentUser.require();
            model.addAttribute("me", me);
            model.addAttribute("unread", notifications.unreadCount(me));
        }
    }

    @ExceptionHandler(AccessDeniedException.class)
    public String forbidden(HttpServletResponse response) {
        response.setStatus(403);
        return "sin-permiso";
    }

    @ExceptionHandler(NotFoundException.class)
    public String notFound(NotFoundException e, Model model, HttpServletResponse response) {
        response.setStatus(404);
        model.addAttribute("message", e.getMessage());
        return "no-encontrado";
    }

    /** Ejecuta una acción de formulario; si rompe una regla, vuelve con el mensaje y el campo. */
    public static String run(RedirectAttributes flash, String successUrl, String errorUrl, Action action) {
        try {
            String message = action.run();
            if (message != null) {
                flash.addFlashAttribute("ok", message);
            }
            return "redirect:" + successUrl;
        } catch (BusinessRuleException e) {
            flash.addFlashAttribute("error", e.getMessage());
            flash.addFlashAttribute("errorCode", e.getCode().name());
            e.getViolations().stream().findFirst().ifPresent(v -> flash.addFlashAttribute("errorField", v.field()));
            return "redirect:" + errorUrl;
        }
    }

    @FunctionalInterface
    public interface Action {
        String run();
    }
}
