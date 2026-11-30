package co.viajesplus.adapter.web;

import co.viajesplus.application.CurrentUserProvider;
import co.viajesplus.application.NotificationService;
import co.viajesplus.domain.model.AppUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class HomeController {

    private final CurrentUserProvider currentUser;
    private final NotificationService notifications;

    public HomeController(CurrentUserProvider currentUser, NotificationService notifications) {
        this.currentUser = currentUser;
        this.notifications = notifications;
    }

    /** HU-06: cada rol entra a su pantalla de trabajo. */
    @GetMapping("/panel")
    public String home() {
        AppUser me = currentUser.require();
        return "redirect:" + switch (me.getRole()) {
            case CLIENTE -> "/mis-reservas";
            case ASESOR -> "/asesor/descuentos";
            case AGENTE -> "/agente/bandeja";
            case PROVEEDOR_HOTEL -> "/proveedor/disponibilidad";
            case COORDINADOR -> "/coordinador/salidas";
            case GUIA, CONDUCTOR -> "/ruta";
            case CONTADOR -> "/contador/pagos";
            case GERENTE -> "/gerente/reporte";
            case ADMIN -> "/admin/usuarios";
        };
    }

    @GetMapping("/sin-permiso")
    public String forbidden() {
        return "sin-permiso";
    }

    @GetMapping("/avisos")
    public String inbox(Model model) {
        AppUser me = currentUser.require();
        model.addAttribute("items", notifications.inbox(me));
        return "avisos";
    }

    @PostMapping("/avisos/leidos")
    public String markRead() {
        notifications.markAllRead(currentUser.require());
        return "redirect:/avisos";
    }
}
