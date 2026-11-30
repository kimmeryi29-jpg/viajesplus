package co.viajesplus.adapter.web;

import co.viajesplus.application.CurrentUserProvider;
import co.viajesplus.application.ItineraryService;
import co.viajesplus.domain.model.AppUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** HU5 (objetivo extendido): guía y conductor ven sus salidas; el guía reporta novedades. */
@Controller
@RequestMapping("/ruta")
public class RouteWebController {

    private final ItineraryService itineraries;
    private final CurrentUserProvider currentUser;

    public RouteWebController(ItineraryService itineraries, CurrentUserProvider currentUser) {
        this.itineraries = itineraries;
        this.currentUser = currentUser;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('GUIA','CONDUCTOR')")
    public String mine(Model model) {
        model.addAttribute("departures", itineraries.myDepartures(currentUser.require()));
        return "ruta/mis-salidas";
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('GUIA','CONDUCTOR','COORDINADOR','GERENTE','ADMIN')")
    public String itinerary(@PathVariable Long id, Model model) {
        AppUser me = currentUser.require();
        model.addAttribute("it", itineraries.itinerary(id, me));
        return "ruta/salida";
    }

    @PostMapping("/{id}/novedades")
    @PreAuthorize("hasRole('GUIA')")
    public String incident(@PathVariable Long id, @RequestParam(name = "mensaje", required = false) String message,
                           RedirectAttributes flash) {
        String url = "/ruta/" + id;
        return WebSupport.run(flash, url, url, () -> {
            itineraries.reportIncident(id, message, currentUser.require());
            return "Registramos la novedad y avisamos a coordinación.";
        });
    }
}
