package co.viajesplus.adapter.web;

import co.viajesplus.application.CurrentUserProvider;
import co.viajesplus.application.DecisionService;
import co.viajesplus.domain.model.Reservation;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bandeja del agente de reservas (PBI-04). */
@Controller
@RequestMapping("/agente")
@PreAuthorize("hasRole('AGENTE')")
public class AgentWebController {

    private final DecisionService decisions;
    private final co.viajesplus.application.ManagementService management;
    private final CurrentUserProvider currentUser;

    public AgentWebController(DecisionService decisions, co.viajesplus.application.ManagementService management,
                              CurrentUserProvider currentUser) {
        this.decisions = decisions;
        this.management = management;
        this.currentUser = currentUser;
    }

    /** HU-50: el agente pide al Gerente una excepción de antelación. */
    @PostMapping("/reservas/{code}/excepcion")
    public String requestException(@PathVariable String code, RedirectAttributes flash) {
        return WebSupport.run(flash, "/agente/bandeja", "/agente/bandeja", () -> {
            management.requestException(code, currentUser.require());
            return "Pediste la excepción de " + code + ". El Gerente recibió el aviso.";
        });
    }

    @GetMapping("/bandeja")
    public String inbox(Model model) {
        List<Reservation> pending = decisions.pendingInbox();
        Map<String, DecisionService.Readiness> checks = new LinkedHashMap<>();
        pending.forEach(r -> checks.put(r.getCode(), decisions.readiness(r)));
        model.addAttribute("pending", pending);
        model.addAttribute("checks", checks);
        return "agente/bandeja";
    }

    @PostMapping("/reservas/{code}/confirmar")
    public String confirm(@PathVariable String code, RedirectAttributes flash) {
        return WebSupport.run(flash, "/agente/bandeja", "/agente/bandeja", () -> {
            decisions.confirm(code, currentUser.require());
            return "Confirmaste " + code + ". El cliente ya tiene el aviso.";
        });
    }

    @PostMapping("/reservas/{code}/rechazar")
    public String reject(@PathVariable String code, @RequestParam(name = "motivo", required = false) String reason,
                         RedirectAttributes flash) {
        flash.addFlashAttribute("target", code);
        return WebSupport.run(flash, "/agente/bandeja", "/agente/bandeja", () -> {
            decisions.reject(code, reason, currentUser.require());
            return "Rechazaste " + code + ". El cupo quedó libre y el cliente recibió el motivo.";
        });
    }
}
