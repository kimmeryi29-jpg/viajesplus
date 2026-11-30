package co.viajesplus.adapter.web;

import co.viajesplus.adapter.persistence.AppUserRepository;
import co.viajesplus.adapter.persistence.ReservationRepository;
import co.viajesplus.application.AccountingService;
import co.viajesplus.application.AuditService;
import co.viajesplus.domain.model.Reservation;
import co.viajesplus.domain.model.ReservationStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Contador (HU-36), Gerente (HU-08, auditoría) y Administrador (usuarios y roles, lectura). */
@Controller
public class BackofficeWebController {

    private final AccountingService accounting;
    private final AuditService audit;
    private final ReservationRepository reservations;
    private final AppUserRepository users;

    public BackofficeWebController(AccountingService accounting, AuditService audit,
                                   ReservationRepository reservations, AppUserRepository users) {
        this.accounting = accounting;
        this.audit = audit;
        this.reservations = reservations;
        this.users = users;
    }

    @GetMapping("/contador/reembolsos")
    @PreAuthorize("hasRole('CONTADOR')")
    public String refunds(Model model) {
        List<Reservation> cancelled = accounting.cancellations();
        model.addAttribute("cancelled", cancelled);
        model.addAttribute("total", accounting.totalRefunds(cancelled));
        model.addAttribute("pending", accounting.pendingRefunds(cancelled));
        return "contador/reembolsos";
    }

    @GetMapping("/gerente/auditoria")
    @PreAuthorize("hasAnyRole('GERENTE','ADMIN')")
    @Transactional(readOnly = true)
    public String auditLog(Model model) {
        Map<ReservationStatus, Long> counts = new EnumMap<>(ReservationStatus.class);
        for (ReservationStatus s : ReservationStatus.values()) {
            counts.put(s, reservations.countByStatus(s));
        }
        model.addAttribute("counts", counts);
        model.addAttribute("entries", audit.recent(200));
        return "gerente/auditoria";
    }

    @GetMapping("/gerente/auditoria/reserva/{id}")
    @PreAuthorize("hasAnyRole('GERENTE','ADMIN')")
    public String auditedReservation(@org.springframework.web.bind.annotation.PathVariable Long id) {
        return reservations.findById(id).map(r -> "redirect:/reservas/" + r.getCode())
                .orElseThrow(() -> new co.viajesplus.application.NotFoundException("No existe la reserva #" + id + "."));
    }

}
