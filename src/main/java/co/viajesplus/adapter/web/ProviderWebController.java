package co.viajesplus.adapter.web;

import co.viajesplus.application.CurrentUserProvider;
import co.viajesplus.application.HotelAvailabilityService;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Hotel;
import co.viajesplus.domain.model.HotelAvailability;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** HU-20: disponibilidad y tarifas del proveedor de hoteles. */
@Controller
@RequestMapping("/proveedor")
@PreAuthorize("hasRole('PROVEEDOR_HOTEL')")
public class ProviderWebController {

    private final HotelAvailabilityService availability;
    private final CurrentUserProvider currentUser;

    public ProviderWebController(HotelAvailabilityService availability, CurrentUserProvider currentUser) {
        this.availability = availability;
        this.currentUser = currentUser;
    }

    @GetMapping("/disponibilidad")
    public String page(Model model) {
        AppUser me = currentUser.require();
        List<Hotel> hotels = availability.myHotels(me);
        Map<String, HotelAvailability> reported = availability.myAvailability(me).stream()
                .collect(Collectors.toMap(a -> a.getHotel().getId() + ":" + a.getDeparture().getId(),
                        Function.identity()));
        model.addAttribute("hotels", hotels);
        model.addAttribute("departures", availability.departuresFor(hotels));
        model.addAttribute("reported", reported);
        return "proveedor/disponibilidad";
    }

    @PostMapping("/disponibilidad")
    public String report(@RequestParam(name = "hotel", required = false) Long hotelId,
                         @RequestParam(name = "salida", required = false) Long departureId,
                         @RequestParam(name = "huespedes", required = false) Integer guests,
                         @RequestParam(name = "tarifa", required = false) BigDecimal rate,
                         @RequestParam(name = "confirmada", defaultValue = "false") boolean confirmed,
                         RedirectAttributes flash) {
        AppUser me = currentUser.require();
        String anchor = "/proveedor/disponibilidad#h" + hotelId + "-s" + departureId;
        return WebSupport.run(flash, anchor, anchor, () -> {
            HotelAvailability a = availability.report(me,
                    new HotelAvailabilityService.ReportCommand(hotelId, departureId, guests, rate, confirmed));
            return a.getHotel().getName() + ": " + (a.isConfirmed() ? "disponibilidad confirmada" : "guardada como tentativa")
                    + " para la salida del " + a.getDeparture().getDepartureDate() + ".";
        });
    }
}
