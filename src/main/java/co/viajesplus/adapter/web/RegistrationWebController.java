package co.viajesplus.adapter.web;

import co.viajesplus.application.AdminService;
import co.viajesplus.domain.rules.BusinessRuleException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Ingreso y registro de clientes desde el sitio público. */
@Controller
public class RegistrationWebController {

    private final AdminService admin;

    public RegistrationWebController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/registro")
    public String form() {
        return "registro";
    }

    @PostMapping("/registro")
    public String register(@RequestParam(name = "nombre", required = false) String fullName,
                           @RequestParam(name = "correo", required = false) String email,
                           @RequestParam(name = "usuario", required = false) String username,
                           @RequestParam(name = "clave", required = false) String password,
                           @RequestParam(name = "clave2", required = false) String password2,
                           Model model, RedirectAttributes flash) {
        model.addAttribute("nombre", fullName);
        model.addAttribute("correo", email);
        model.addAttribute("usuario", username);
        if (password != null && !password.equals(password2)) {
            model.addAttribute("error", "Las dos contraseñas no coinciden.");
            model.addAttribute("errorField", "password");
            return "registro";
        }
        try {
            var user = admin.registerCustomer(new AdminService.UserCommand(username, fullName, email, null, password));
            flash.addFlashAttribute("ok", "Creamos tu cuenta. Ingresa con el usuario " + user.getUsername() + ".");
            flash.addFlashAttribute("usuario", user.getUsername());
            return "redirect:/login";
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            e.getViolations().stream().findFirst().ifPresent(v -> model.addAttribute("errorField", v.field()));
            return "registro";
        }
    }
}
