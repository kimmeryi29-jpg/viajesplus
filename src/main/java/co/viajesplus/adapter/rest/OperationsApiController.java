package co.viajesplus.adapter.rest;

import co.viajesplus.adapter.rest.dto.ApiDtos.*;
import co.viajesplus.application.*;
import co.viajesplus.domain.model.AppUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Operación: salidas, hoteles, tours, contabilidad y auditoría")
public class OperationsApiController {

    private final AssignmentService assignments;
    private final HotelAvailabilityService availability;
    private final ItineraryService itineraries;
    private final AccountingService accounting;
    private final AuditService audit;
    private final CurrentUserProvider currentUser;

    public OperationsApiController(AssignmentService assignments, HotelAvailabilityService availability,
                                   ItineraryService itineraries, AccountingService accounting, AuditService audit,
                                   CurrentUserProvider currentUser) {
        this.assignments = assignments;
        this.availability = availability;
        this.itineraries = itineraries;
        this.accounting = accounting;
        this.audit = audit;
        this.currentUser = currentUser;
    }

    @GetMapping("/departures/{id}/hotels")
    @PreAuthorize("hasAnyRole('COORDINADOR','AGENTE')")
    @Operation(summary = "Hoteles con disponibilidad informada para la salida")
    public List<HotelOptionResponse> hotels(@PathVariable Long id) {
        return assignments.hotelOptions(id).stream().map(HotelOptionResponse::of).toList();
    }

    @PutMapping("/departures/{id}/crew")
    @PreAuthorize("hasRole('COORDINADOR')")
    @Operation(summary = "Asignar guía y conductor (HU-26..30): 422 CRUCE_GUIA / CRUCE_CONDUCTOR")
    public DepartureResponse crew(@PathVariable Long id, @RequestBody(required = false) CrewRequest body) {
        CrewRequest b = body == null ? new CrewRequest(null, null) : body;
        return DepartureResponse.of(assignments.assignCrew(id, b.guideId(), b.driverId(), currentUser.require()));
    }

    @PatchMapping("/departures/{id}/capacity")
    @PreAuthorize("hasRole('COORDINADOR')")
    @Operation(summary = "Ajustar el cupo de una salida (no por debajo de lo confirmado)")
    public DepartureResponse capacity(@PathVariable Long id, @RequestBody(required = false) CapacityRequest body) {
        return DepartureResponse.of(assignments.changeCapacity(id, body == null ? null : body.capacity(), currentUser.require()));
    }

    @PutMapping("/hotel-availability")
    @PreAuthorize("hasRole('PROVEEDOR_HOTEL')")
    @Operation(summary = "Informar disponibilidad y tarifa de mi hotel para una salida (HU-20)")
    public HotelOptionResponse report(@RequestBody(required = false) AvailabilityRequest body) {
        AvailabilityRequest b = body == null ? new AvailabilityRequest(null, null, null, null, null) : body;
        return HotelOptionResponse.of(availability.report(currentUser.require(), new HotelAvailabilityService.ReportCommand(
                b.hotelId(), b.departureId(), b.guestCapacity(), b.ratePerNight(), Boolean.TRUE.equals(b.confirmed()))));
    }

    @GetMapping("/refunds")
    @PreAuthorize("hasRole('CONTADOR')")
    @Operation(summary = "Cancelaciones con porcentaje, monto y fecha del reembolso (HU-36)")
    public List<ReservationResponse> refunds() {
        return accounting.cancellations().stream().map(ReservationResponse::of).toList();
    }

    @GetMapping("/audit")
    @PreAuthorize("hasAnyRole('GERENTE','ADMIN')")
    @Operation(summary = "Últimos registros de auditoría")
    public List<AuditResponse> audit(@RequestParam(defaultValue = "100") int limit) {
        return audit.recent(Math.min(Math.max(limit, 1), 500)).stream().map(AuditResponse::of).toList();
    }

    @GetMapping("/tours/{departureId}/itinerary")
    @PreAuthorize("hasAnyRole('GUIA','CONDUCTOR','COORDINADOR','GERENTE','ADMIN')")
    @Operation(summary = "HU5 (extendido): itinerario, grupo y hotel de la salida; otra salida responde 403")
    public ItineraryResponse itinerary(@PathVariable Long departureId) {
        AppUser viewer = currentUser.require();
        ItineraryService.Itinerary it = itineraries.itinerary(departureId, viewer);
        return new ItineraryResponse(DepartureResponse.of(it.departure()), it.departure().getTourPackage().getName(),
                it.departure().getTourPackage().getItineraryDays(), it.travelerCount(),
                it.travelers().stream().map(r -> new GroupMember(r.getCode(), r.getCustomer().getFullName(),
                        r.getTravelers(), r.getHotel() == null ? null : r.getHotel().getName())).toList(),
                it.incidents().stream().map(IncidentResponse::of).toList());
    }

    @PostMapping("/tours/{departureId}/incidents")
    @PreAuthorize("hasRole('GUIA')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "HU-45 (extendido): reportar una novedad del grupo")
    public IncidentResponse incident(@PathVariable Long departureId, @RequestBody(required = false) IncidentRequest body) {
        return IncidentResponse.of(itineraries.reportIncident(departureId, body == null ? null : body.message(),
                currentUser.require()));
    }
}
