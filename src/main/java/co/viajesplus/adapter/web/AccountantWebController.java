package co.viajesplus.adapter.web;

import co.viajesplus.application.AccountingService;
import co.viajesplus.application.CurrentUserProvider;
import co.viajesplus.application.ReservationService;
import co.viajesplus.domain.model.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumSet;

/** Contador: cartera y pagos (HU-46), facturas (HU-47) y reembolsos pagados (HU-48). */
@Controller
public class AccountantWebController {

    private final AccountingService accounting;
    private final ReservationService reservations;
    private final CurrentUserProvider currentUser;

    public AccountantWebController(AccountingService accounting, ReservationService reservations,
                                   CurrentUserProvider currentUser) {
        this.accounting = accounting;
        this.reservations = reservations;
        this.currentUser = currentUser;
    }

    @GetMapping("/contador/pagos")
    @PreAuthorize("hasRole('CONTADOR')")
    public String accounts(Model model) {
        var accounts = accounting.accounts();
        model.addAttribute("accounts", accounts);
        model.addAttribute("receivable", accounts.stream().map(AccountingService.Account::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("collected", accounts.stream().map(AccountingService.Account::paid)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        return "contador/pagos";
    }

    @GetMapping("/contador/reservas/{code}")
    @PreAuthorize("hasRole('CONTADOR')")
    public String account(@PathVariable String code, Model model) {
        Reservation r = reservations.get(code, currentUser.require());
        if (r.getStatus() != ReservationStatus.CONFIRMADA) {
            return "redirect:/reservas/" + code;
        }
        model.addAttribute("a", accounting.account(r));
        model.addAttribute("methods", PaymentMethod.values());
        model.addAttribute("today", LocalDate.now());
        return "contador/cuenta";
    }

    @PostMapping("/contador/reservas/{code}/pagos")
    @PreAuthorize("hasRole('CONTADOR')")
    public String pay(@PathVariable String code,
                      @RequestParam(name = "valor", required = false) BigDecimal amount,
                      @RequestParam(name = "medio", required = false) PaymentMethod method,
                      @RequestParam(name = "referencia", required = false) String reference,
                      @RequestParam(name = "fecha", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidOn,
                      RedirectAttributes flash) {
        String url = "/contador/reservas/" + code;
        return WebSupport.run(flash, url, url, () -> {
            Payment p = accounting.recordPayment(code, new AccountingService.PaymentCommand(amount, method, reference, paidOn),
                    currentUser.require());
            return "Registraste " + co.viajesplus.application.Formats.money(p.getAmount()) + " en " + code + ".";
        });
    }

    @PostMapping("/contador/reservas/{code}/factura")
    @PreAuthorize("hasRole('CONTADOR')")
    public String invoice(@PathVariable String code, RedirectAttributes flash) {
        String url = "/contador/reservas/" + code;
        return WebSupport.run(flash, url, url, () -> {
            Invoice i = accounting.issueInvoice(code, currentUser.require());
            return "Emitiste la factura " + i.getNumber() + " y se la enviamos al cliente.";
        });
    }

    @GetMapping("/contador/facturas")
    @PreAuthorize("hasRole('CONTADOR')")
    public String invoices(Model model) {
        model.addAttribute("invoices", accounting.invoices());
        return "contador/facturas";
    }

    /** La factura la ven el Contador, el Gerente, el Administrador y el cliente dueño de la reserva. */
    @GetMapping("/facturas/{number}")
    public String invoiceView(@PathVariable String number, Model model) {
        AppUser me = currentUser.require();
        Invoice invoice = accounting.invoice(number);
        boolean owner = me.getRole() == Role.CLIENTE && invoice.getReservation().belongsTo(me);
        if (!owner && !EnumSet.of(Role.CONTADOR, Role.GERENTE, Role.ADMIN).contains(me.getRole())) {
            throw new AccessDeniedException("Esta factura no es tuya.");
        }
        model.addAttribute("inv", invoice);
        model.addAttribute("payments", accounting.account(invoice.getReservation()).payments());
        return "factura";
    }

    @PostMapping("/contador/reembolsos/{code}/pagado")
    @PreAuthorize("hasRole('CONTADOR')")
    public String refundPaid(@PathVariable String code, RedirectAttributes flash) {
        return WebSupport.run(flash, "/contador/reembolsos", "/contador/reembolsos", () -> {
            accounting.markRefundPaid(code, currentUser.require());
            return "Marcaste como pagado el reembolso de " + code + ".";
        });
    }

    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public String badInput(RedirectAttributes flash, jakarta.servlet.http.HttpServletRequest request) {
        flash.addFlashAttribute("error", "Revisa el valor y la fecha del pago.");
        String path = request.getRequestURI().replace("/pagos", "");
        return "redirect:" + path;
    }

}
