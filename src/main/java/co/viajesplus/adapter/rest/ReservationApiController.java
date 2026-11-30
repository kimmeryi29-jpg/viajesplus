package co.viajesplus.adapter.rest;

import co.viajesplus.adapter.rest.dto.ApiDtos.*;
import co.viajesplus.application.*;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Reservation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reservations")
@Tag(name = "Reservas")
public class ReservationApiController {

    private final ReservationService reservations;
    private final DecisionService decisions;
    private final AssignmentService assignments;
    private final AuditService audit;
    private final CurrentUserProvider currentUser;

    public ReservationApiController(ReservationService reservations, DecisionService decisions,
                                    AssignmentService assignments, AuditService audit, CurrentUserProvider currentUser) {
        this.reservations = reservations;
        this.decisions = decisions;
        this.assignments = assignments;
        this.audit = audit;
        this.currentUser = currentUser;
    }

    @PostMapping
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Solicitar una reserva: queda PENDIENTE (HU-13, HU-14)")
    public ResponseEntity<ReservationResponse> request(@RequestBody(required = false) ReservationRequest body) {
        ReservationRequest b = body == null ? new ReservationRequest(null, null, null) : body;
        Reservation r = reservations.request(currentUser.require(),
                new ReservationService.RequestCommand(b.packageId(), b.departureDate(), b.travelers()));
        return ResponseEntity.created(URI.create("/api/v1/reservations/" + r.getCode())).body(ReservationResponse.of(r));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Mis reservas y su estado (HU-15)")
    public List<ReservationResponse> mine() {
        return reservations.mine(currentUser.require()).stream().map(ReservationResponse::of).toList();
    }

    @GetMapping("/pending")
    @PreAuthorize("hasRole('AGENTE')")
    @Operation(summary = "Bandeja del agente: PENDIENTE de la salida más cercana a la más lejana (HU-16)")
    public List<ReservationResponse> pending() {
        return decisions.pendingInbox().stream().map(ReservationResponse::of).toList();
    }

    @GetMapping("/{code}")
    @Operation(summary = "Detalle de una reserva (otro cliente recibe 403)")
    public ReservationResponse get(@PathVariable String code) {
        return ReservationResponse.of(reservations.get(code, currentUser.require()));
    }

    @PostMapping("/{code}/confirm")
    @PreAuthorize("hasRole('AGENTE')")
    @Operation(summary = "Confirmar (HU-17..20): 422 CUPO_INSUFICIENTE, ANTELACION_INSUFICIENTE o SIN_DISPONIBILIDAD")
    public ReservationResponse confirm(@PathVariable String code) {
        return ReservationResponse.of(decisions.confirm(code, currentUser.require()));
    }

    @PostMapping("/{code}/reject")
    @PreAuthorize("hasRole('AGENTE')")
    @Operation(summary = "Rechazar con motivo (HU-21): sin motivo 422 MOTIVO_REQUERIDO")
    public ReservationResponse reject(@PathVariable String code, @RequestBody(required = false) RejectRequest body) {
        return ReservationResponse.of(decisions.reject(code, body == null ? null : body.reason(), currentUser.require()));
    }

    @PostMapping("/{code}/hotel")
    @PreAuthorize("hasRole('COORDINADOR')")
    @Operation(summary = "Asignar hotel a una reserva CONFIRMADA (HU-24, HU-25)")
    public ReservationResponse assignHotel(@PathVariable String code, @RequestBody(required = false) HotelAssignmentRequest body) {
        return ReservationResponse.of(assignments.assignHotel(code, body == null ? null : body.hotelId(), currentUser.require()));
    }

    @GetMapping("/{code}/cancellation-preview")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Cuánto se reembolsaría si cancelo hoy (CR-001)")
    public RefundPreviewResponse cancellationPreview(@PathVariable String code) {
        return RefundPreviewResponse.of(code, reservations.previewCancellation(code, currentUser.require()));
    }

    @PostMapping("/{code}/cancel")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Cancelar con reembolso (HU-31..36 · RN-07, RN-08)")
    public ReservationResponse cancel(@PathVariable String code) {
        return ReservationResponse.of(reservations.cancel(code, currentUser.require()));
    }

    @GetMapping("/{code}/audit")
    @PreAuthorize("hasAnyRole('GERENTE','ADMIN')")
    @Operation(summary = "Historial auditado de la reserva (HU-08 · REQ-VIA-011)")
    public List<AuditResponse> audit(@PathVariable String code) {
        AppUser viewer = currentUser.require();
        Reservation r = reservations.get(code, viewer);
        return audit.forReservation(r.getId()).stream().map(AuditResponse::of).toList();
    }
}
