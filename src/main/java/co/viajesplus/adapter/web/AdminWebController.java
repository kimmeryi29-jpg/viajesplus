package co.viajesplus.adapter.web;

import co.viajesplus.application.AdminService;
import co.viajesplus.application.CurrentUserProvider;
import co.viajesplus.domain.model.Departure;
import co.viajesplus.domain.model.Role;
import co.viajesplus.domain.model.TourPackage;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/** Administrador: usuarios y roles (HU-52) y catálogo de paquetes y salidas (HU-53). */
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminWebController {

    private final AdminService admin;
    private final CurrentUserProvider currentUser;

    public AdminWebController(AdminService admin, CurrentUserProvider currentUser) {
        this.admin = admin;
        this.currentUser = currentUser;
    }

    // ---- usuarios

    @GetMapping("/usuarios")
    public String users(Model model) {
        model.addAttribute("users", admin.users());
        model.addAttribute("roles", Role.values());
        return "admin/usuarios";
    }

    @PostMapping("/usuarios")
    public String create(@RequestParam(name = "usuario", required = false) String username,
                         @RequestParam(name = "nombre", required = false) String fullName,
                         @RequestParam(name = "correo", required = false) String email,
                         @RequestParam(name = "rol", required = false) Role role,
                         @RequestParam(name = "clave", required = false) String password,
                         RedirectAttributes flash) {
        flash.addFlashAttribute("draft", new String[]{username, fullName, email, role == null ? "" : role.name()});
        return WebSupport.run(flash, "/admin/usuarios", "/admin/usuarios#nuevo", () -> {
            var u = admin.createUser(new AdminService.UserCommand(username, fullName, email, role, password), currentUser.require());
            flash.addFlashAttribute("draft", null);
            return "Creaste a " + u.getFullName() + " como " + u.getRole().label() + ".";
        });
    }

    @GetMapping("/usuarios/{id}")
    public String user(@PathVariable Long id, Model model) {
        model.addAttribute("u", admin.user(id));
        model.addAttribute("roles", Role.values());
        return "admin/usuario";
    }

    @PostMapping("/usuarios/{id}")
    public String update(@PathVariable Long id, @RequestParam(name = "nombre", required = false) String fullName,
                         @RequestParam(name = "correo", required = false) String email,
                         @RequestParam(name = "rol", required = false) Role role, RedirectAttributes flash) {
        String url = "/admin/usuarios/" + id;
        return WebSupport.run(flash, url, url, () -> {
            var u = admin.updateUser(id, fullName, email, role, currentUser.require());
            return "Guardaste los cambios de " + u.getFullName() + ".";
        });
    }

    @PostMapping("/usuarios/{id}/estado")
    public String toggle(@PathVariable Long id, @RequestParam(name = "activo") boolean active, RedirectAttributes flash) {
        String url = "/admin/usuarios/" + id;
        return WebSupport.run(flash, url, url, () -> {
            var u = admin.setActive(id, active, currentUser.require());
            return active ? u.getFullName() + " puede volver a ingresar." : u.getFullName() + " ya no puede ingresar.";
        });
    }

    @PostMapping("/usuarios/{id}/clave")
    public String password(@PathVariable Long id, @RequestParam(name = "clave", required = false) String password,
                           RedirectAttributes flash) {
        String url = "/admin/usuarios/" + id;
        return WebSupport.run(flash, url, url, () -> {
            var u = admin.resetPassword(id, password, currentUser.require());
            return "Cambiaste la contraseña de " + u.getFullName() + ".";
        });
    }

    // ---- catálogo

    @GetMapping("/catalogo")
    public String catalog(Model model) {
        model.addAttribute("packages", admin.packages());
        model.addAttribute("admin", admin);
        return "admin/catalogo";
    }

    @PostMapping("/catalogo")
    public String createPackage(@RequestParam(name = "codigo", required = false) String code,
                                @RequestParam(name = "nombre", required = false) String name,
                                @RequestParam(name = "destino", required = false) String destination,
                                @RequestParam(name = "iata", required = false) String iata,
                                @RequestParam(name = "region", required = false) String region,
                                @RequestParam(name = "descripcion", required = false) String description,
                                @RequestParam(name = "tarifa", required = false) BigDecimal price,
                                @RequestParam(name = "dias", required = false) Integer days,
                                @RequestParam(name = "itinerario", required = false) String itinerary,
                                RedirectAttributes flash) {
        flash.addFlashAttribute("draft", new String[]{code, name, destination, iata, region, description,
                price == null ? "" : price.toPlainString(), days == null ? "" : days.toString(), itinerary});
        Long[] id = new Long[1];
        String result = WebSupport.run(flash, "/admin/catalogo", "/admin/catalogo#nuevo", () -> {
            TourPackage p = admin.createPackage(new AdminService.PackageCommand(code, name, destination, iata, region,
                    description, price, days, itinerary), currentUser.require());
            id[0] = p.getId();
            flash.addFlashAttribute("draft", null);
            return "Creaste " + p.getName() + ". Ya se puede cotizar; prográmale salidas para que se pueda reservar.";
        });
        return id[0] != null ? "redirect:/admin/catalogo/" + id[0] : result;
    }

    @GetMapping("/catalogo/{id}")
    public String tourPackage(@PathVariable Long id, Model model) {
        TourPackage p = admin.packages().stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> new co.viajesplus.application.NotFoundException("No existe el paquete " + id + "."));
        model.addAttribute("p", p);
        model.addAttribute("departures", admin.departuresOf(id));
        return "admin/paquete";
    }

    @PostMapping("/catalogo/{id}")
    public String updatePackage(@PathVariable Long id,
                                @RequestParam(name = "nombre", required = false) String name,
                                @RequestParam(name = "destino", required = false) String destination,
                                @RequestParam(name = "iata", required = false) String iata,
                                @RequestParam(name = "region", required = false) String region,
                                @RequestParam(name = "descripcion", required = false) String description,
                                @RequestParam(name = "tarifa", required = false) BigDecimal price,
                                @RequestParam(name = "dias", required = false) Integer days,
                                @RequestParam(name = "itinerario", required = false) String itinerary,
                                RedirectAttributes flash) {
        String url = "/admin/catalogo/" + id;
        return WebSupport.run(flash, url, url, () -> {
            TourPackage p = admin.updatePackage(id, new AdminService.PackageCommand(null, name, destination, iata, region,
                    description, price, days, itinerary), currentUser.require());
            return "Guardaste " + p.getName() + ".";
        });
    }

    @PostMapping("/catalogo/{id}/salidas")
    public String addDeparture(@PathVariable Long id,
                               @RequestParam(name = "fecha", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                               @RequestParam(name = "hora", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime time,
                               @RequestParam(name = "punto", required = false) String meetingPoint,
                               @RequestParam(name = "cupo", required = false) Integer capacity,
                               RedirectAttributes flash) {
        String url = "/admin/catalogo/" + id;
        return WebSupport.run(flash, url, url + "#salidas", () -> {
            Departure d = admin.addDeparture(id, new AdminService.DepartureCommand(date, time, meetingPoint, capacity),
                    currentUser.require());
            return "Programaste la salida del " + d.getDepartureDate() + " con " + d.getCapacity() + " plazas.";
        });
    }

    @PostMapping("/salidas/{departureId}")
    public String updateDeparture(@PathVariable Long departureId, @RequestParam(name = "paquete") Long packageId,
                                  @RequestParam(name = "fecha", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                  @RequestParam(name = "hora", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime time,
                                  @RequestParam(name = "punto", required = false) String meetingPoint,
                                  @RequestParam(name = "cupo", required = false) Integer capacity,
                                  RedirectAttributes flash) {
        String url = "/admin/catalogo/" + packageId + "#salidas";
        return WebSupport.run(flash, url, url, () -> {
            Departure d = admin.updateDeparture(departureId, new AdminService.DepartureCommand(date, time, meetingPoint, capacity),
                    currentUser.require());
            return "Guardaste la salida del " + d.getDepartureDate() + ".";
        });
    }
}
