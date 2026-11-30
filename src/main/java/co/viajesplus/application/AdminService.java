package co.viajesplus.application;

import co.viajesplus.adapter.persistence.AppUserRepository;
import co.viajesplus.adapter.persistence.DepartureRepository;
import co.viajesplus.adapter.persistence.TourPackageRepository;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Departure;
import co.viajesplus.domain.model.Role;
import co.viajesplus.domain.model.TourPackage;
import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.ErrorCode;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Administración: HU-52 (usuarios y roles) y HU-53 (catálogo de paquetes y salidas).
 * También el registro público de clientes desde la página de inicio.
 */
@Service
public class AdminService {

    private static final Pattern USERNAME = Pattern.compile("[a-z0-9._-]{3,30}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern IATA = Pattern.compile("[A-Z]{3}");
    private static final Pattern PACKAGE_CODE = Pattern.compile("[A-Z0-9-]{3,20}");

    private final AppUserRepository users;
    private final TourPackageRepository packages;
    private final DepartureRepository departures;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    private final Clock clock;

    public AdminService(AppUserRepository users, TourPackageRepository packages, DepartureRepository departures,
                        PasswordEncoder encoder, AuditService audit, Clock clock) {
        this.users = users;
        this.packages = packages;
        this.departures = departures;
        this.encoder = encoder;
        this.audit = audit;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ HU-52 usuarios

    public record UserCommand(String username, String fullName, String email, Role role, String password) {
    }

    @Transactional(readOnly = true)
    public List<AppUser> users() {
        return users.findAllByOrderByRoleAscFullNameAsc();
    }

    @Transactional(readOnly = true)
    public AppUser user(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("No existe el usuario " + id + "."));
    }

    @Transactional
    public AppUser createUser(UserCommand cmd, AppUser admin) {
        AppUser created = newUser(cmd, cmd.role());
        audit.entityChanged("USUARIO", created.getId(), "CREAR_USUARIO", admin,
                created.getUsername() + " · rol " + created.getRole().name());
        return created;
    }

    /** Registro público: siempre crea un Cliente. */
    @Transactional
    public AppUser registerCustomer(UserCommand cmd) {
        AppUser created = newUser(cmd, Role.CLIENTE);
        audit.entityChanged("USUARIO", created.getId(), "REGISTRARSE", created, "registro desde el sitio público");
        return created;
    }

    private AppUser newUser(UserCommand cmd, Role role) {
        List<BusinessRuleException.FieldViolation> errors = new ArrayList<>();
        String username = cmd.username() == null ? "" : cmd.username().strip().toLowerCase(Locale.ROOT);
        if (!USERNAME.matcher(username).matches()) {
            errors.add(new BusinessRuleException.FieldViolation("username", "Usa de 3 a 30 letras minúsculas, números, punto o guion."));
        }
        validatePerson(cmd.fullName(), cmd.email(), errors);
        if (role == null) {
            errors.add(new BusinessRuleException.FieldViolation("role", "Elige el rol."));
        }
        validatePassword(cmd.password(), errors);
        throwIfAny(errors);
        if (users.findByUsername(username).isPresent()) {
            throw new BusinessRuleException(ErrorCode.USUARIO_EXISTENTE, "El usuario «" + username + "» ya existe; elige otro.",
                    List.of(new BusinessRuleException.FieldViolation("username", "Ya existe.")));
        }
        return users.save(new AppUser(username, encoder.encode(cmd.password()), cmd.fullName().strip(),
                cmd.email().strip().toLowerCase(Locale.ROOT), role));
    }

    @Transactional
    public AppUser updateUser(Long id, String fullName, String email, Role role, AppUser admin) {
        AppUser user = user(id);
        List<BusinessRuleException.FieldViolation> errors = new ArrayList<>();
        validatePerson(fullName, email, errors);
        if (role == null) errors.add(new BusinessRuleException.FieldViolation("role", "Elige el rol."));
        throwIfAny(errors);
        if (user.getId().equals(admin.getId()) && role != Role.ADMIN) {
            throw BusinessRuleException.invalidField("role", "No puedes quitarte a ti mismo el rol de Administrador.");
        }
        Role before = user.getRole();
        user.update(fullName.strip(), email.strip().toLowerCase(Locale.ROOT), role);
        users.saveAndFlush(user);
        audit.entityChanged("USUARIO", user.getId(), "EDITAR_USUARIO", admin,
                user.getUsername() + (before != role ? " · rol " + before.name() + " → " + role.name() : " · datos"));
        return user;
    }

    /** Un usuario desactivado ya no puede iniciar sesión (UserDetails.disabled). */
    @Transactional
    public AppUser setActive(Long id, boolean active, AppUser admin) {
        AppUser user = user(id);
        if (user.getId().equals(admin.getId()) && !active) {
            throw BusinessRuleException.invalidField("active", "No puedes desactivar tu propia cuenta.");
        }
        user.setActive(active);
        users.saveAndFlush(user);
        audit.entityChanged("USUARIO", user.getId(), active ? "ACTIVAR_USUARIO" : "DESACTIVAR_USUARIO", admin, user.getUsername());
        return user;
    }

    @Transactional
    public AppUser resetPassword(Long id, String password, AppUser admin) {
        AppUser user = user(id);
        List<BusinessRuleException.FieldViolation> errors = new ArrayList<>();
        validatePassword(password, errors);
        throwIfAny(errors);
        user.changePasswordHash(encoder.encode(password));
        users.saveAndFlush(user);
        audit.entityChanged("USUARIO", user.getId(), "CAMBIAR_CLAVE", admin, user.getUsername());
        return user;
    }

    private static void validatePerson(String fullName, String email, List<BusinessRuleException.FieldViolation> errors) {
        if (fullName == null || fullName.strip().length() < 3) {
            errors.add(new BusinessRuleException.FieldViolation("fullName", "Escribe el nombre completo."));
        }
        if (email == null || !EMAIL.matcher(email.strip()).matches()) {
            errors.add(new BusinessRuleException.FieldViolation("email", "Escribe un correo válido."));
        }
    }

    private static void validatePassword(String password, List<BusinessRuleException.FieldViolation> errors) {
        if (password == null || password.length() < 8) {
            errors.add(new BusinessRuleException.FieldViolation("password", "La contraseña necesita al menos 8 caracteres."));
        }
    }

    private static void throwIfAny(List<BusinessRuleException.FieldViolation> errors) {
        if (!errors.isEmpty()) {
            throw new BusinessRuleException(ErrorCode.DATOS_INVALIDOS, errors.get(0).message(), errors);
        }
    }

    // ------------------------------------------------------------------ HU-53 catálogo

    public record PackageCommand(String code, String name, String destination, String iata, String region,
                                 String description, BigDecimal pricePerPerson, Integer durationDays, String itinerary) {
    }

    public record DepartureCommand(LocalDate date, LocalTime time, String meetingPoint, Integer capacity) {
    }

    @Transactional(readOnly = true)
    public List<TourPackage> packages() {
        return packages.findAllByOrderByPricePerPersonAsc();
    }

    @Transactional(readOnly = true)
    public List<Departure> departuresOf(Long packageId) {
        return departures.findByTourPackageIdAndDepartureDateGreaterThanOrderByDepartureDate(packageId,
                LocalDate.now(clock).minusDays(1));
    }

    @Transactional
    public TourPackage createPackage(PackageCommand cmd, AppUser admin) {
        String code = cmd.code() == null ? "" : cmd.code().strip().toUpperCase(Locale.ROOT);
        List<BusinessRuleException.FieldViolation> errors = new ArrayList<>();
        if (!PACKAGE_CODE.matcher(code).matches()) {
            errors.add(new BusinessRuleException.FieldViolation("code", "Usa de 3 a 20 letras mayúsculas, números o guion (p. ej. CTG-02)."));
        }
        validatePackage(cmd, errors);
        throwIfAny(errors);
        if (packages.findAll().stream().anyMatch(p -> p.getCode().equals(code))) {
            throw new BusinessRuleException(ErrorCode.CODIGO_EXISTENTE, "Ya existe el paquete " + code + ".",
                    List.of(new BusinessRuleException.FieldViolation("code", "Ya existe.")));
        }
        TourPackage p = packages.save(new TourPackage(code, cmd.name().strip(), cmd.destination().strip(),
                cmd.iata().strip().toUpperCase(Locale.ROOT), cmd.region().strip(), cmd.description().strip(),
                cmd.pricePerPerson(), cmd.durationDays(), cmd.itinerary().strip()));
        audit.entityChanged("PAQUETE", p.getId(), "CREAR_PAQUETE", admin, code + " · " + Formats.money(p.getPricePerPerson()));
        return p;
    }

    @Transactional
    public TourPackage updatePackage(Long id, PackageCommand cmd, AppUser admin) {
        TourPackage p = packages.findById(id).orElseThrow(() -> new NotFoundException("No existe el paquete " + id + "."));
        List<BusinessRuleException.FieldViolation> errors = new ArrayList<>();
        validatePackage(cmd, errors);
        throwIfAny(errors);
        BigDecimal before = p.getPricePerPerson();
        p.update(cmd.name().strip(), cmd.destination().strip(), cmd.iata().strip().toUpperCase(Locale.ROOT),
                cmd.region().strip(), cmd.description().strip(), cmd.pricePerPerson(), cmd.durationDays(), cmd.itinerary().strip());
        packages.saveAndFlush(p);
        audit.entityChanged("PAQUETE", p.getId(), "EDITAR_PAQUETE", admin,
                p.getCode() + (before.compareTo(p.getPricePerPerson()) != 0
                        ? " · tarifa " + Formats.money(before) + " → " + Formats.money(p.getPricePerPerson()) : ""));
        return p;
    }

    private static void validatePackage(PackageCommand cmd, List<BusinessRuleException.FieldViolation> errors) {
        if (blank(cmd.name())) errors.add(new BusinessRuleException.FieldViolation("name", "Escribe el nombre del paquete."));
        if (blank(cmd.destination())) errors.add(new BusinessRuleException.FieldViolation("destination", "Escribe el destino."));
        if (cmd.iata() == null || !IATA.matcher(cmd.iata().strip().toUpperCase(Locale.ROOT)).matches()) {
            errors.add(new BusinessRuleException.FieldViolation("iata", "Usa el código de 3 letras del aeropuerto o terminal (p. ej. CTG)."));
        }
        if (blank(cmd.region())) errors.add(new BusinessRuleException.FieldViolation("region", "Escribe la región."));
        if (blank(cmd.description())) errors.add(new BusinessRuleException.FieldViolation("description", "Describe el paquete."));
        if (cmd.pricePerPerson() == null || cmd.pricePerPerson().signum() <= 0) {
            errors.add(new BusinessRuleException.FieldViolation("pricePerPerson", "La tarifa por persona debe ser mayor que cero."));
        }
        if (cmd.durationDays() == null || cmd.durationDays() < 1 || cmd.durationDays() > 30) {
            errors.add(new BusinessRuleException.FieldViolation("durationDays", "La duración va de 1 a 30 días."));
        }
        if (blank(cmd.itinerary())) {
            errors.add(new BusinessRuleException.FieldViolation("itinerary", "Escribe el itinerario, un día por línea."));
        }
    }

    @Transactional
    public Departure addDeparture(Long packageId, DepartureCommand cmd, AppUser admin) {
        TourPackage p = packages.findById(packageId).orElseThrow(() -> new NotFoundException("No existe el paquete " + packageId + "."));
        validateDeparture(cmd, true);
        if (departures.findByTourPackageIdAndDepartureDate(packageId, cmd.date()).isPresent()) {
            throw BusinessRuleException.invalidField("date", "Este paquete ya tiene una salida el " + cmd.date() + ".");
        }
        Departure d = departures.save(new Departure(p, cmd.date(), cmd.time(), cmd.meetingPoint().strip(), cmd.capacity()));
        audit.entityChanged("SALIDA", d.getId(), "CREAR_SALIDA", admin,
                p.getCode() + " · " + cmd.date() + " · cupo " + cmd.capacity());
        return d;
    }

    @Transactional
    public Departure updateDeparture(Long departureId, DepartureCommand cmd, AppUser admin) {
        Departure d = departures.findById(departureId).orElseThrow(() -> new NotFoundException("No existe la salida " + departureId + "."));
        validateDeparture(cmd, !cmd.date().equals(d.getDepartureDate()));
        boolean moved = !cmd.date().equals(d.getDepartureDate()) || !cmd.time().equals(d.getDepartureTime());
        if (moved && d.getSeatsHeld() > 0) {
            throw new BusinessRuleException(ErrorCode.SALIDA_CON_RESERVAS,
                    "La salida tiene " + d.getSeatsHeld() + " plazas reservadas; no se puede cambiar su fecha ni su hora.");
        }
        if (cmd.capacity() < d.getSeatsConfirmed()) {
            throw BusinessRuleException.invalidField("capacity",
                    "Ya hay " + d.getSeatsConfirmed() + " plazas confirmadas; el cupo no puede ser menor.");
        }
        d.reschedule(cmd.date(), cmd.time(), cmd.meetingPoint().strip());
        d.changeCapacity(cmd.capacity());
        departures.saveAndFlush(d);
        audit.entityChanged("SALIDA", d.getId(), "EDITAR_SALIDA", admin, cmd.date() + " · cupo " + cmd.capacity());
        return d;
    }

    private void validateDeparture(DepartureCommand cmd, boolean dateMustBeFuture) {
        List<BusinessRuleException.FieldViolation> errors = new ArrayList<>();
        if (cmd.date() == null) {
            errors.add(new BusinessRuleException.FieldViolation("date", "Elige la fecha de salida."));
        } else if (dateMustBeFuture && !cmd.date().isAfter(LocalDate.now(clock))) {
            errors.add(new BusinessRuleException.FieldViolation("date", "La fecha de salida debe ser futura."));
        }
        if (cmd.time() == null) errors.add(new BusinessRuleException.FieldViolation("time", "Indica la hora de salida."));
        if (blank(cmd.meetingPoint())) errors.add(new BusinessRuleException.FieldViolation("meetingPoint", "Indica el punto de encuentro."));
        if (cmd.capacity() == null || cmd.capacity() < 1 || cmd.capacity() > 200) {
            errors.add(new BusinessRuleException.FieldViolation("capacity", "El cupo va de 1 a 200 plazas."));
        }
        throwIfAny(errors);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
