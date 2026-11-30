package co.viajesplus.adapter.web;

import co.viajesplus.application.CurrentUserProvider;
import co.viajesplus.application.ManagementService;
import co.viajesplus.domain.model.ReservationStatus;
import co.viajesplus.domain.rules.BusinessRuleException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;

/** Asesor (propone descuentos) y Gerente (HU-49 aprueba descuentos, HU-50 excepciones, HU-51 reporte). */
@Controller
public class ManagerWebController {

    private final ManagementService management;
    private final CurrentUserProvider currentUser;

    public ManagerWebController(ManagementService management, CurrentUserProvider currentUser) {
        this.management = management;
        this.currentUser = currentUser;
    }

    // ---- Asesor

    @GetMapping("/asesor/descuentos")
    @PreAuthorize("hasRole('ASESOR')")
    public String advisorDiscounts(Model model) {
        model.addAttribute("reservations", management.discountableReservations());
        model.addAttribute("waiting", management.reservationsWithPendingDiscount());
        model.addAttribute("recent", management.recentDiscounts());
        return "asesor/descuentos";
    }

    @PostMapping("/asesor/reservas/{code}/descuento")
    @PreAuthorize("hasRole('ASESOR')")
    public String propose(@PathVariable String code, @RequestParam(name = "porcentaje", required = false) BigDecimal percent,
                          @RequestParam(name = "motivo", required = false) String reason, RedirectAttributes flash) {
        flash.addFlashAttribute("target", code);
        return WebSupport.run(flash, "/asesor/descuentos", "/asesor/descuentos", () -> {
            management.proposeDiscount(code, percent, reason, currentUser.require());
            return "Enviaste el descuento de " + code + " al Gerente para su aprobación.";
        });
    }

    // ---- Gerente

    @GetMapping("/gerente/descuentos")
    @PreAuthorize("hasRole('GERENTE')")
    public String discounts(Model model) {
        model.addAttribute("pending", management.pendingDiscounts());
        model.addAttribute("recent", management.recentDiscounts());
        return "gerente/descuentos";
    }

    @PostMapping("/gerente/descuentos/{id}")
    @PreAuthorize("hasRole('GERENTE')")
    public String decide(@PathVariable Long id, @RequestParam(name = "decision") String decision,
                         @RequestParam(name = "nota", required = false) String note, RedirectAttributes flash) {
        boolean approve = "aprobar".equals(decision);
        return WebSupport.run(flash, "/gerente/descuentos", "/gerente/descuentos", () -> {
            var d = management.decideDiscount(id, approve, note, currentUser.require());
            return (approve ? "Aprobaste" : "Rechazaste") + " el descuento de " + d.getReservation().getCode() + ".";
        });
    }

    @GetMapping("/gerente/excepciones")
    @PreAuthorize("hasRole('GERENTE')")
    public String exceptions(Model model) {
        model.addAttribute("candidates", management.exceptionCandidates());
        model.addAttribute("authorized", management.authorizedExceptions());
        return "gerente/excepciones";
    }

    @PostMapping("/gerente/excepciones/{code}")
    @PreAuthorize("hasRole('GERENTE')")
    public String authorize(@PathVariable String code, @RequestParam(name = "motivo", required = false) String reason,
                            RedirectAttributes flash) {
        flash.addFlashAttribute("target", code);
        return WebSupport.run(flash, "/gerente/excepciones", "/gerente/excepciones", () -> {
            management.authorizeException(code, reason, currentUser.require());
            return "Autorizaste la excepción de " + code + ". Avisamos a los agentes de reservas.";
        });
    }

    @GetMapping("/gerente/reporte")
    @PreAuthorize("hasRole('GERENTE')")
    public String report(@RequestParam(name = "estado", required = false) String status,
                         @RequestParam(name = "destino", required = false) String destination,
                         @RequestParam(name = "mes", required = false) String month, Model model) {
        ManagementService.ReportFilter filter;
        try {
            filter = filter(status, destination, month);
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            filter = new ManagementService.ReportFilter(null, null, null);
        }
        model.addAttribute("report", management.report(filter));
        model.addAttribute("statuses", ReservationStatus.values());
        model.addAttribute("destinations", management.destinations());
        model.addAttribute("estado", status);
        model.addAttribute("destino", destination);
        model.addAttribute("mes", month);
        return "gerente/reporte";
    }

    @GetMapping("/gerente/reporte.csv")
    @PreAuthorize("hasRole('GERENTE')")
    public ResponseEntity<byte[]> reportCsv(@RequestParam(name = "estado", required = false) String status,
                                            @RequestParam(name = "destino", required = false) String destination,
                                            @RequestParam(name = "mes", required = false) String month) {
        String csv = management.toCsv(management.report(filter(status, destination, month)));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("reporte-reservas.csv").build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    private static ManagementService.ReportFilter filter(String status, String destination, String month) {
        ReservationStatus st = null;
        if (status != null && !status.isBlank()) {
            try {
                st = ReservationStatus.valueOf(status);
            } catch (IllegalArgumentException e) {
                throw BusinessRuleException.invalidField("estado", "Estado no válido.");
            }
        }
        YearMonth ym = null;
        if (month != null && !month.isBlank()) {
            try {
                ym = YearMonth.parse(month);
            } catch (java.time.format.DateTimeParseException e) {
                throw BusinessRuleException.invalidField("mes", "Usa el formato AAAA-MM.");
            }
        }
        return new ManagementService.ReportFilter(st, destination == null || destination.isBlank() ? null : destination, ym);
    }
}
