package co.viajesplus.adapter.rest;

import co.viajesplus.adapter.rest.dto.ApiDtos.*;
import co.viajesplus.application.*;
import co.viajesplus.domain.model.PaymentMethod;
import co.viajesplus.domain.model.ReservationStatus;
import co.viajesplus.domain.model.Role;
import co.viajesplus.domain.rules.BusinessRuleException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/** HU-46 a HU-53: pagos, facturas, reembolsos, descuentos, excepciones, reportes y administración. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Contabilidad, gerencia y administración")
public class ManagementApiController {

    private final AccountingService accounting;
    private final ManagementService management;
    private final AdminService admin;
    private final ReservationService reservations;
    private final CurrentUserProvider currentUser;

    public ManagementApiController(AccountingService accounting, ManagementService management, AdminService admin,
                                   ReservationService reservations, CurrentUserProvider currentUser) {
        this.accounting = accounting;
        this.management = management;
        this.admin = admin;
        this.reservations = reservations;
        this.currentUser = currentUser;
    }

    // ---- Contador

    @PostMapping("/reservations/{code}/payments")
    @PreAuthorize("hasRole('CONTADOR')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "HU-46: registrar un pago (fecha, valor y medio) de una reserva confirmada")
    public PaymentResponse pay(@PathVariable String code, @RequestBody(required = false) PaymentRequest body) {
        PaymentRequest b = body == null ? new PaymentRequest(null, null, null, null) : body;
        return PaymentResponse.of(accounting.recordPayment(code,
                new AccountingService.PaymentCommand(b.amount(), method(b.method()), b.reference(), b.paidOn()),
                currentUser.require()));
    }

    @GetMapping("/reservations/{code}/payments")
    @PreAuthorize("hasAnyRole('CONTADOR','GERENTE','CLIENTE')")
    @Operation(summary = "Pagos de la reserva (el cliente solo ve los de sus reservas)")
    public List<PaymentResponse> payments(@PathVariable String code) {
        var r = reservations.get(code, currentUser.require());
        return accounting.account(r).payments().stream().map(PaymentResponse::of).toList();
    }

    @PostMapping("/reservations/{code}/invoice")
    @PreAuthorize("hasRole('CONTADOR')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "HU-47: emitir la factura de una reserva pagada; se envía al cliente")
    public InvoiceResponse invoice(@PathVariable String code) {
        return InvoiceResponse.of(accounting.issueInvoice(code, currentUser.require()));
    }

    @PostMapping("/reservations/{code}/refund/paid")
    @PreAuthorize("hasRole('CONTADOR')")
    @Operation(summary = "HU-48: el reembolso pasa de pendiente a pagado con su fecha")
    public ReservationResponse refundPaid(@PathVariable String code) {
        return ReservationResponse.of(accounting.markRefundPaid(code, currentUser.require()));
    }

    // ---- Asesor y Gerente

    @PostMapping("/reservations/{code}/discounts")
    @PreAuthorize("hasRole('ASESOR')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "HU-49: proponer un descuento; queda por aprobar")
    public DiscountResponse proposeDiscount(@PathVariable String code, @RequestBody(required = false) DiscountRequestBody body) {
        return DiscountResponse.of(management.proposeDiscount(code, body == null ? null : body.percent(),
                body == null ? null : body.reason(), currentUser.require()));
    }

    @GetMapping("/discounts/pending")
    @PreAuthorize("hasRole('GERENTE')")
    public List<DiscountResponse> pendingDiscounts() {
        return management.pendingDiscounts().stream().map(DiscountResponse::of).toList();
    }

    @PostMapping("/discounts/{id}/approve")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "HU-49: aprobar; el total de la reserva baja y queda auditado")
    public DiscountResponse approve(@PathVariable Long id, @RequestBody(required = false) NoteRequest body) {
        return DiscountResponse.of(management.decideDiscount(id, true, body == null ? null : body.note(), currentUser.require()));
    }

    @PostMapping("/discounts/{id}/reject")
    @PreAuthorize("hasRole('GERENTE')")
    public DiscountResponse reject(@PathVariable Long id, @RequestBody(required = false) NoteRequest body) {
        return DiscountResponse.of(management.decideDiscount(id, false, body == null ? null : body.note(), currentUser.require()));
    }

    @PostMapping("/reservations/{code}/exception")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "HU-50: autorizar confirmar con menos de 5 días; exige motivo y queda auditada")
    public ReservationResponse exception(@PathVariable String code, @RequestBody(required = false) ReasonRequest body) {
        return ReservationResponse.of(management.authorizeException(code, body == null ? null : body.reason(), currentUser.require()));
    }

    @GetMapping("/reports/reservations")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "HU-51: reservas por estado, destino y mes (filtros opcionales)")
    public ReportResponse report(@RequestParam(required = false) String status, @RequestParam(required = false) String destination,
                                 @RequestParam(required = false) String month) {
        var r = management.report(filter(status, destination, month));
        return new ReportResponse(r.count(), r.travelers(), r.amount(), r.byStatus(), r.byDestination(), r.byMonth(),
                r.rows().stream().map(ReservationResponse::of).toList());
    }

    @GetMapping(value = "/reports/reservations.csv", produces = "text/csv")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "HU-51: exportar el reporte a CSV")
    public ResponseEntity<String> reportCsv(@RequestParam(required = false) String status,
                                            @RequestParam(required = false) String destination,
                                            @RequestParam(required = false) String month) {
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"reporte-reservas.csv\"")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(management.toCsv(management.report(filter(status, destination, month))));
    }

    // ---- Administrador

    @GetMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> users() {
        return admin.users().stream().map(UserResponse::of).toList();
    }

    @PostMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "HU-52: crear un usuario con su rol")
    public UserResponse createUser(@RequestBody(required = false) UserRequest b) {
        UserRequest body = b == null ? new UserRequest(null, null, null, null, null) : b;
        return UserResponse.of(admin.createUser(new AdminService.UserCommand(body.username(), body.fullName(), body.email(),
                role(body.role()), body.password()), currentUser.require()));
    }

    @PutMapping("/admin/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateUser(@PathVariable Long id, @RequestBody UserRequest body) {
        return UserResponse.of(admin.updateUser(id, body.fullName(), body.email(), role(body.role()), currentUser.require()));
    }

    @PostMapping("/admin/users/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "HU-52: un usuario desactivado ya no puede iniciar sesión")
    public UserResponse deactivate(@PathVariable Long id) {
        return UserResponse.of(admin.setActive(id, false, currentUser.require()));
    }

    @PostMapping("/admin/users/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse activate(@PathVariable Long id) {
        return UserResponse.of(admin.setActive(id, true, currentUser.require()));
    }

    @PostMapping("/admin/packages")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "HU-53: crear un paquete; queda disponible para cotizar")
    public PackageResponse createPackage(@RequestBody PackageRequest b) {
        var p = admin.createPackage(packageCommand(b), currentUser.require());
        return PackageResponse.of(p, List.of());
    }

    @PutMapping("/admin/packages/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public PackageResponse updatePackage(@PathVariable Long id, @RequestBody PackageRequest b) {
        var p = admin.updatePackage(id, packageCommand(b), currentUser.require());
        return PackageResponse.of(p, admin.departuresOf(id));
    }

    @PostMapping("/admin/packages/{id}/departures")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "HU-53: programar una salida con su fecha, hora, punto de encuentro y cupo")
    public DepartureResponse addDeparture(@PathVariable Long id, @RequestBody DepartureRequest b) {
        return DepartureResponse.of(admin.addDeparture(id,
                new AdminService.DepartureCommand(b.date(), b.time(), b.meetingPoint(), b.capacity()), currentUser.require()));
    }

    // ---- utilidades

    private static AdminService.PackageCommand packageCommand(PackageRequest b) {
        return new AdminService.PackageCommand(b.code(), b.name(), b.destination(), b.iata(), b.region(), b.description(),
                b.pricePerPerson(), b.durationDays(), b.itinerary());
    }

    static PaymentMethod method(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return PaymentMethod.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw BusinessRuleException.invalidField("method", "Medio de pago no válido: usa EFECTIVO, TRANSFERENCIA, TARJETA o PSE.");
        }
    }

    static Role role(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Role.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw BusinessRuleException.invalidField("role", "Rol no válido.");
        }
    }

    static ManagementService.ReportFilter filter(String status, String destination, String month) {
        ReservationStatus st = null;
        if (status != null && !status.isBlank()) {
            try {
                st = ReservationStatus.valueOf(status.strip().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw BusinessRuleException.invalidField("status", "Estado no válido.");
            }
        }
        YearMonth ym = null;
        if (month != null && !month.isBlank()) {
            try {
                ym = YearMonth.parse(month.strip());
            } catch (DateTimeParseException e) {
                throw BusinessRuleException.invalidField("month", "Usa el formato AAAA-MM.");
            }
        }
        return new ManagementService.ReportFilter(st, destination == null || destination.isBlank() ? null : destination.strip(), ym);
    }
}
