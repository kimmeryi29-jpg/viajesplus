package co.viajesplus.adapter.web;

import co.viajesplus.application.AssignmentService;
import co.viajesplus.application.CurrentUserProvider;
import co.viajesplus.domain.model.Departure;
import co.viajesplus.domain.model.Reservation;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/** PBI-05: el coordinador arma cada salida (hotel por reserva, guía y conductor). */
@Controller
@RequestMapping("/coordinador")
@PreAuthorize("hasRole('COORDINADOR')")
public class CoordinatorWebController {

    private final AssignmentService assignments;
    private final CurrentUserProvider currentUser;

    public CoordinatorWebController(AssignmentService assignments, CurrentUserProvider currentUser) {
        this.assignments = assignments;
        this.currentUser = currentUser;
    }

    @GetMapping("/salidas")
    public String departures(Model model) {
        model.addAttribute("departures", assignments.upcomingDepartures());
        return "coordinador/salidas";
    }

    @GetMapping("/salidas/{id}")
    public String departure(@PathVariable Long id, Model model) {
        Departure d = assignments.departure(id);
        List<Reservation> active = assignments.activeReservations(id);
        model.addAttribute("d", d);
        model.addAttribute("reservations", active);
        model.addAttribute("hotels", assignments.hotelOptions(id));
        model.addAttribute("guides", assignments.guides());
        model.addAttribute("drivers", assignments.drivers());
        return "coordinador/salida";
    }

    @PostMapping("/salidas/{id}/tour")
    public String crew(@PathVariable Long id, @RequestParam(name = "guia", required = false) Long guideId,
                       @RequestParam(name = "conductor", required = false) Long driverId, RedirectAttributes flash) {
        String url = "/coordinador/salidas/" + id;
        return WebSupport.run(flash, url, url, () -> {
            assignments.assignCrew(id, guideId, driverId, currentUser.require());
            return "Guardaste el equipo de la salida. Avisamos al guía y al conductor.";
        });
    }

    @PostMapping("/salidas/{id}/cupo")
    public String capacity(@PathVariable Long id, @RequestParam(name = "cupo", required = false) Integer capacity,
                           RedirectAttributes flash) {
        String url = "/coordinador/salidas/" + id;
        return WebSupport.run(flash, url, url, () -> {
            Departure d = assignments.changeCapacity(id, capacity, currentUser.require());
            return "El cupo de la salida quedó en " + d.getCapacity() + " plazas.";
        });
    }

    @PostMapping("/salidas/{id}/reservas/{code}/hotel")
    public String hotel(@PathVariable Long id, @PathVariable String code,
                        @RequestParam(name = "hotel", required = false) Long hotelId, RedirectAttributes flash) {
        String url = "/coordinador/salidas/" + id;
        flash.addFlashAttribute("target", code);
        return WebSupport.run(flash, url, url, () -> {
            Reservation r = assignments.assignHotel(code, hotelId, currentUser.require());
            return code + " queda en " + r.getHotel().getName() + ".";
        });
    }
}
