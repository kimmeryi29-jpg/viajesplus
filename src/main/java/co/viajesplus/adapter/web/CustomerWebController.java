package co.viajesplus.adapter.web;

import co.viajesplus.application.*;
import co.viajesplus.domain.model.ReservationStatus;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Reservation;
import co.viajesplus.domain.model.Role;
import co.viajesplus.domain.model.TourPackage;
import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.Quote;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

/** Catálogo, cotización, solicitud, mis reservas y cancelación (PBI-03, PBI-06, PBI-09). */
@Controller
public class CustomerWebController {

    private final CatalogService catalog;
    private final ReservationService reservations;
    private final AuditService audit;
    private final AccountingService accounting;
    private final CurrentUserProvider currentUser;

    public CustomerWebController(CatalogService catalog, ReservationService reservations, AuditService audit,
                                 AccountingService accounting, CurrentUserProvider currentUser) {
        this.catalog = catalog;
        this.reservations = reservations;
        this.audit = audit;
        this.accounting = accounting;
        this.currentUser = currentUser;
    }

    /** Página de inicio pública: tablero de próximas salidas y catálogo. */
    @GetMapping("/")
    public String landing(Model model) {
        model.addAttribute("board", catalog.nextDepartures(8));
        model.addAttribute("packages", catalog.packages());
        model.addAttribute("catalog", catalog);
        return "inicio";
    }

    @GetMapping("/paquetes")
    public String packages(Model model) {
        model.addAttribute("packages", catalog.packages());
        model.addAttribute("catalog", catalog);
        return "cliente/paquetes";
    }

    /** Reservar exige sesión: si no la hay, Spring lleva al ingreso y luego vuelve aquí. */
    @GetMapping("/paquetes/{id}/reservar")
    public String startBooking(@PathVariable Long id, @RequestParam(name = "viajeros", required = false) Integer travelers) {
        return "redirect:/paquetes/" + id + (travelers != null ? "?viajeros=" + travelers : "") + "#reservar";
    }

    @GetMapping("/paquetes/{id}")
    public String tourPackage(@PathVariable Long id, @RequestParam(name = "viajeros", required = false) Integer travelers,
                              Model model) {
        TourPackage p = catalog.tourPackage(id);
        int n = travelers == null ? 2 : travelers;
        model.addAttribute("pkg", p);
        model.addAttribute("departures", catalog.upcomingDepartures(id));
        model.addAttribute("travelers", n);
        model.addAttribute("maxTravelers", catalog.maxTravelers());
        try {
            Quote quote = catalog.quote(id, n);
            model.addAttribute("quote", quote);
        } catch (BusinessRuleException e) {
            model.addAttribute("quoteError", e.getMessage());
        }
        return "cliente/paquete";
    }

    @PostMapping("/paquetes/{id}/solicitar")
    @PreAuthorize("hasRole('CLIENTE')")
    public String request(@PathVariable Long id,
                          @RequestParam(name = "fecha", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                          @RequestParam(name = "viajeros", required = false) Integer travelers,
                          RedirectAttributes flash) {
        AppUser me = currentUser.require();
        String[] code = new String[1];
        String back = "/paquetes/" + id + (travelers != null ? "?viajeros=" + travelers : "");
        String result = WebSupport.run(flash, "/mis-reservas", back, () -> {
            Reservation r = reservations.request(me, new ReservationService.RequestCommand(id, date, travelers));
            code[0] = r.getCode();
            return "Enviamos tu solicitud " + r.getCode() + ". Queda pendiente hasta que un agente la revise.";
        });
        if (code[0] != null) {
            flash.addFlashAttribute("highlight", code[0]);
        }
        return result;
    }

    @GetMapping("/mis-reservas")
    @PreAuthorize("hasRole('CLIENTE')")
    public String mine(Model model) {
        model.addAttribute("reservations", reservations.mine(currentUser.require()));
        return "cliente/mis-reservas";
    }

    @GetMapping("/reservas/{code}")
    public String detail(@PathVariable String code, Model model) {
        AppUser me = currentUser.require();
        Reservation r = reservations.get(code, me);
        model.addAttribute("r", r);
        if (r.getStatus() == ReservationStatus.CONFIRMADA) {
            model.addAttribute("account", accounting.account(r));
        }
        if (me.getRole() == Role.GERENTE || me.getRole() == Role.ADMIN) {
            model.addAttribute("trail", audit.forReservation(r.getId()));
        }
        return "cliente/reserva";
    }

    @GetMapping("/reservas/{code}/cancelar")
    @PreAuthorize("hasRole('CLIENTE')")
    public String cancelPreview(@PathVariable String code, Model model, RedirectAttributes flash) {
        AppUser me = currentUser.require();
        Reservation r = reservations.get(code, me);
        try {
            model.addAttribute("refund", reservations.previewCancellation(code, me));
        } catch (BusinessRuleException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/reservas/" + code;
        }
        model.addAttribute("r", r);
        return "cliente/cancelar";
    }

    @PostMapping("/reservas/{code}/cancelar")
    @PreAuthorize("hasRole('CLIENTE')")
    public String cancel(@PathVariable String code, RedirectAttributes flash) {
        AppUser me = currentUser.require();
        return WebSupport.run(flash, "/mis-reservas", "/reservas/" + code, () -> {
            Reservation r = reservations.cancel(code, me);
            return "Cancelaste " + r.getCode() + ". "
                    + (r.getRefundAmount().signum() > 0
                    ? "Te reembolsaremos " + co.viajesplus.application.Formats.money(r.getRefundAmount()) + "."
                    : "No aplica reembolso por la fecha.");
        });
    }
}
