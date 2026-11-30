package co.viajesplus.config;

import co.viajesplus.adapter.persistence.*;
import co.viajesplus.application.*;
import co.viajesplus.domain.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Segunda tanda de datos de demostración, pensada para la exposición: más clientes, salidas
 * y reservas en todos los estados, para que cada rol tenga qué mostrar sin crear nada antes.
 *
 * <p>Corre después de {@link DemoDataSeeder} y también sobre una base que ya tiene datos:
 * si el usuario {@code cliente6} no existe, agrega la tanda; si existe, no hace nada. Así se
 * puede desplegar sobre Render sin borrar lo que ya se probó en la página.
 *
 * <p>Las fechas se calculan desde el día en que corre: salidas a 4, 6, 11, 20, 30 y 45 días,
 * que cubren los bordes de antelación (5 días) y de reembolso (7 y 15 días). Todo pasa por los
 * casos de uso, así que deja auditoría y avisos reales. Un paso que falle no detiene el arranque.
 * En el proyecto completo agrega además pagos, facturas, descuentos, excepciones y novedades.
 * Contraseña de todos los usuarios: viajes2026
 */
@Component
@Order(20)
@ConditionalOnProperty(name = "viajesplus.demo-data", havingValue = "true")
public class DemoDataExtras implements ApplicationRunner {

    static final String MARKER_USER = "cliente6";
    private static final Logger log = LoggerFactory.getLogger(DemoDataExtras.class);
    private static final int[] OFFSETS = {4, 6, 11, 20, 30, 45};

    private final AppUserRepository users;
    private final TourPackageRepository packages;
    private final DepartureRepository departures;
    private final HotelRepository hotels;
    private final HotelAvailabilityService availabilityService;
    private final ReservationService reservationService;
    private final DecisionService decisionService;
    private final AssignmentService assignmentService;
    private final AccountingService accountingService;
    private final ManagementService managementService;
    private final ItineraryService itineraryService;
    private final PasswordEncoder encoder;
    private final Clock clock;

    private final List<String> failures = new ArrayList<>();
    private final Map<String, Departure> dep = new HashMap<>();
    private final Map<String, AppUser> u = new HashMap<>();

    public DemoDataExtras(AppUserRepository users, TourPackageRepository packages, DepartureRepository departures,
                          HotelRepository hotels, HotelAvailabilityService availabilityService,
                          ReservationService reservationService, DecisionService decisionService,
                          AssignmentService assignmentService, AccountingService accountingService,
                          ManagementService managementService, ItineraryService itineraryService,
                          PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.packages = packages;
        this.departures = departures;
        this.hotels = hotels;
        this.availabilityService = availabilityService;
        this.reservationService = reservationService;
        this.decisionService = decisionService;
        this.assignmentService = assignmentService;
        this.accountingService = accountingService;
        this.managementService = managementService;
        this.itineraryService = itineraryService;
        this.encoder = encoder;
        this.clock = clock;
    }

    /** Pasos que fallaron en este arranque (las pruebas exigen que esté vacía). */
    public List<String> failures() {
        return List.copyOf(failures);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.findByUsername(MARKER_USER).isPresent()) {
            return;
        }
        for (String name : List.of("cliente", "cliente2", "agente", "coordinador", "proveedor", "proveedor2",
                "guia", "guia2", "conductor", "conductor2", "contador", "gerente", "asesor")) {
            users.findByUsername(name).ifPresent(user -> u.put(name, user));
        }
        Map<String, TourPackage> pkg = packages.findAll().stream()
                .collect(Collectors.toMap(TourPackage::getIata, Function.identity(), (a, b) -> a));
        if (u.size() < 13 || pkg.size() < 7) {
            log.warn("Datos extra de demostración omitidos: faltan usuarios o paquetes base.");
            return;
        }

        createUsers();
        createDepartures(pkg);
        Map<String, Hotel> hotel = createHotelsAndAvailability();
        Map<String, Reservation> res = createReservations(pkg, hotel);
        moreForTheFullScope(res);

        log.info("Datos extra de demostración creados: {} usuarios, {} salidas y {} reservas nuevas ({} pasos fallidos)",
                6, dep.size(), res.size(), failures.size());
    }

    /** Alcance completo (HU-42 a HU-53): pagos, facturas, reembolsos pagados, descuentos, excepciones y novedades. */
    protected void moreForTheFullScope(Map<String, Reservation> res) {
        LocalDate today = LocalDate.now(clock);
        AppUser accountant = user("contador");
        AppUser manager = user("gerente");
        AppUser advisor = user("asesor");
        AppUser agent = user("agente");

        // HU-49: descuentos del asesor; uno espera, uno aprobado y uno rechazado (antes de cualquier pago)
        discount(res, "p-ctg20", "10", "Clienta frecuente: es su tercer viaje con la agencia este año.", advisor);
        discount(res, "p-adz30", "15", "Grupo familiar de cuatro que llega referido por una agencia aliada.", advisor)
                .ifPresent(d -> attempt("aprobar descuento p-adz30", () -> managementService.decideDiscount(
                        d.getId(), true, "Aprobado: el referido trae más reservas en enero.", manager)));
        discount(res, "p-smr45", "25", "El cliente pide igualar una oferta de otra agencia.", advisor)
                .ifPresent(d -> attempt("rechazar descuento p-smr45", () -> managementService.decideDiscount(
                        d.getId(), false, "Supera lo que permite el margen de temporada alta.", manager)));

        // HU-50: el agente pide una excepción de antelación y el Gerente autoriza otra
        if (res.containsKey("p-ctg4")) {
            attempt("pedir excepción p-ctg4", () -> {
                managementService.requestException(res.get("p-ctg4").getCode(), agent);
                return Boolean.TRUE;
            });
        }
        if (res.containsKey("p-mde4")) {
            attempt("autorizar excepción p-mde4", () -> managementService.authorizeException(res.get("p-mde4").getCode(),
                    "Viaja a un congreso médico en Medellín; la fecha la fijó el organizador.", manager));
        }

        // HU-46/47: pagos en uno o varios abonos; las pagadas por completo tienen factura
        pay(res, "c-smr30", 0.5, PaymentMethod.TRANSFERENCIA, "TRX-61840", today.minusDays(3), accountant);
        pay(res, "c-smr30", 0.5, PaymentMethod.PSE, "PSE-904211", today, accountant);
        invoice(res, "c-smr30", accountant);
        pay(res, "c-axm20a", 1.0, PaymentMethod.TARJETA, null, today.minusDays(1), accountant);
        invoice(res, "c-axm20a", accountant);
        pay(res, "c-adz6", 1.0, PaymentMethod.TRANSFERENCIA, "TRX-61902", today.minusDays(2), accountant);
        invoice(res, "c-adz6", accountant);
        pay(res, "c-ctg45", 0.4, PaymentMethod.EFECTIVO, null, today, accountant);
        pay(res, "c-let30", 0.3, PaymentMethod.PSE, "PSE-905377", today.minusDays(1), accountant);
        pay(res, "c-nva30", 0.5, PaymentMethod.TARJETA, null, today, accountant);

        // HU-48: un reembolso ya pagado; los demás quedan por pagar
        if (res.containsKey("x-adz20")) {
            attempt("pagar reembolso x-adz20", () -> accountingService.markRefundPaid(res.get("x-adz20").getCode(), accountant));
        }

        // HU-45: novedades reportadas por los guías asignados
        incident("SMR+30", "guia3", "La entrada al Tayrona por Cañaveral abre a las 8:00; ajustamos la salida del bus a las 6:30.");
        incident("LET+30", "guia", "Lancha a Puerto Nariño confirmada; los viajeros deben llevar repelente y chaleco.");
        incident("AXM+20", "guia3", "Pronóstico de lluvia en Cocora: recomendar botas pantaneras.");
    }

    private Optional<DiscountRequest> discount(Map<String, Reservation> res, String id, String percent, String reason,
                                              AppUser advisor) {
        if (!res.containsKey(id)) {
            return Optional.empty();
        }
        return attempt("descuento " + id, () -> managementService.proposeDiscount(res.get(id).getCode(),
                new BigDecimal(percent), reason, advisor));
    }

    private void pay(Map<String, Reservation> res, String id, double share, PaymentMethod method, String reference,
                     LocalDate paidOn, AppUser accountant) {
        if (!res.containsKey(id)) {
            return;
        }
        Reservation r = res.get(id);
        attempt("pago " + id, () -> {
            BigDecimal balance = accountingService.account(r).balance();
            BigDecimal amount = share >= 1.0 ? balance
                    : r.getTotalAmount().multiply(BigDecimal.valueOf(share)).setScale(0, java.math.RoundingMode.HALF_UP).min(balance);
            return accountingService.recordPayment(r.getCode(),
                    new AccountingService.PaymentCommand(amount, method, reference, paidOn), accountant);
        });
    }

    private void invoice(Map<String, Reservation> res, String id, AppUser accountant) {
        if (res.containsKey(id)) {
            attempt("factura " + id, () -> accountingService.issueInvoice(res.get(id).getCode(), accountant));
        }
    }

    private void incident(String key, String guide, String message) {
        Departure d = departure(key);
        if (d != null) {
            attempt("novedad " + key, () -> itineraryService.reportIncident(d.getId(), message, user(guide)));
        }
    }

    // ------------------------------------------------------------------ usuarios

    private void createUsers() {
        String hash = encoder.encode(DemoDataSeeder.DEMO_PASSWORD);
        Object[][] people = {
                {"cliente3", "Valeria Herrera Quintero", Role.CLIENTE},
                {"cliente4", "Sebastián Morales Rojas", Role.CLIENTE},
                {"cliente5", "Daniela Cárdenas Ospina", Role.CLIENTE},
                {"guia3", "Carolina Méndez Pardo", Role.GUIA},
                {"conductor3", "Wilson Ardila Rueda", Role.CONDUCTOR},
                {MARKER_USER, "Mateo Gutiérrez Silva", Role.CLIENTE},   // el último: marca la tanda como hecha
        };
        for (Object[] p : people) {
            String username = (String) p[0];
            AppUser user = users.findByUsername(username).orElseGet(() -> users.save(new AppUser(username, hash,
                    (String) p[1], username + "@demo.viajesplus.co", (Role) p[2])));
            u.put(username, user);
        }
    }

    // ------------------------------------------------------------------ salidas y hoteles

    private void createDepartures(Map<String, TourPackage> pkg) {
        LocalDate today = LocalDate.now(clock);
        String airport = "Aeropuerto El Dorado, muelle nacional, puerta 5";
        for (TourPackage p : pkg.values()) {
            boolean byRoad = p.getIata().equals("NVA");
            String meeting = byRoad ? "Terminal del Sur, Bogotá, plataforma 2" : airport;
            for (int i = 0; i < OFFSETS.length; i++) {
                int offset = OFFSETS[i];
                LocalDate date = today.plusDays(offset);
                LocalTime time = byRoad ? LocalTime.of(5, 30) : LocalTime.of(6 + i % 4, i % 2 == 0 ? 15 : 45);
                // Eje Cafetero a 20 días queda casi lleno: muestra «pocas plazas» y CUPO_INSUFICIENTE al pedir de más
                int capacity = p.getIata().equals("AXM") && offset == 20 ? 12 : 20 + (i % 3) * 2;
                String key = p.getIata() + "+" + offset;
                attempt("salida " + key, () -> {
                    Departure d = departures.findByTourPackageIdAndDepartureDate(p.getId(), date)
                            .orElseGet(() -> departures.save(new Departure(p, date, time, meeting, capacity)));
                    dep.put(key, d);
                    return d;
                });
            }
        }
    }

    private Map<String, Hotel> createHotelsAndAvailability() {
        Map<String, Hotel> byName = new HashMap<>();
        hotels.findAll().forEach(h -> byName.put(h.getName(), h));
        Hotel tayrona = byName.computeIfAbsent("Hotel Arrecifes Tayrona", n -> hotels.save(
                new Hotel(n, "Santa Marta", "Troncal del Caribe km 32, Cañaveral", 4, u.get("proveedor"))));
        Hotel cocora = byName.computeIfAbsent("Hostal Palmas de Cocora", n -> hotels.save(
                new Hotel(n, "Eje Cafetero", "Calle 6 # 4-20, Salento", 3, u.get("proveedor2"))));

        Map<String, Hotel> main = new HashMap<>();
        main.put("CTG", byName.get("Casa Lorenzo Getsemaní"));
        main.put("ADZ", byName.get("Posada Spratt Bight"));
        main.put("SMR", byName.get("Hotel Rodadero Azul"));
        main.put("AXM", byName.get("Finca El Mirador de Salento"));
        main.put("LET", byName.get("Maloca Lodge Leticia"));
        main.put("NVA", byName.get("Estadero Los Cardones"));
        main.put("MDE", byName.get("Hotel Laureles 70"));
        Map<String, BigDecimal> rates = Map.of("CTG", new BigDecimal("380000"), "ADZ", new BigDecimal("320000"),
                "SMR", new BigDecimal("260000"), "AXM", new BigDecimal("240000"), "LET", new BigDecimal("290000"),
                "NVA", new BigDecimal("150000"), "MDE", new BigDecimal("270000"));

        dep.forEach((key, d) -> {
            String iata = key.substring(0, 3);
            Hotel h = main.get(iata);
            if (h == null) {
                return;
            }
            // MDE+30 queda tentativa: el agente ve SIN_DISPONIBILIDAD en su bandeja
            boolean confirmed = !key.equals("MDE+30");
            report(h, d, d.getCapacity(), rates.get(iata), confirmed);
        });
        Hotel bocagrande = byName.get("Hotel Bocagrande Mar");
        for (String key : List.of("CTG+20", "CTG+45")) {
            if (bocagrande != null && dep.containsKey(key)) {
                report(bocagrande, dep.get(key), 10, new BigDecimal("290000"), true);
            }
        }
        for (String key : List.of("SMR+11", "SMR+30", "SMR+45")) {
            if (dep.containsKey(key)) report(tayrona, dep.get(key), 8, new BigDecimal("410000"), true);
        }
        for (String key : List.of("AXM+11", "AXM+30")) {
            if (dep.containsKey(key)) report(cocora, dep.get(key), 6, new BigDecimal("180000"), false);
        }
        main.put("SMR2", tayrona);
        return main;
    }

    private void report(Hotel h, Departure d, int capacity, BigDecimal rate, boolean confirmed) {
        attempt("disponibilidad " + h.getName() + " " + d.getDepartureDate(), () -> availabilityService.report(
                h.getProvider(), new HotelAvailabilityService.ReportCommand(h.getId(), d.getId(), capacity, rate, confirmed)));
    }

    // ------------------------------------------------------------------ reservas

    private Map<String, Reservation> createReservations(Map<String, TourPackage> pkg, Map<String, Hotel> hotel) {
        Map<String, Reservation> res = new LinkedHashMap<>();
        AppUser agent = u.get("agente");
        AppUser coord = u.get("coordinador");

        // Pendientes: la bandeja del agente tiene de todo
        book(res, "p-ctg20", "cliente3", pkg, "CTG+20", 2);       // lista para confirmar
        book(res, "p-adz30", "cliente4", pkg, "ADZ+30", 4);       // lista para confirmar
        book(res, "p-axm11", "cliente5", pkg, "AXM+11", 3);
        book(res, "p-mde30", MARKER_USER, pkg, "MDE+30", 2);      // hotel sin confirmar: SIN_DISPONIBILIDAD
        book(res, "p-let20", "cliente", pkg, "LET+20", 2);
        book(res, "p-smr45", "cliente2", pkg, "SMR+45", 5);
        book(res, "p-nva11", "cliente4", pkg, "NVA+11", 6);
        book(res, "p-ctg4", MARKER_USER, pkg, "CTG+4", 2);        // a 4 días: ANTELACION_INSUFICIENTE
        book(res, "p-mde4", "cliente5", pkg, "MDE+4", 1);         // a 4 días: ANTELACION_INSUFICIENTE

        // Confirmadas: el cliente puede ver la vista previa de 100 %, 50 % y 0 %
        confirmed(res, "c-smr30", "cliente3", pkg, "SMR+30", 2, agent);
        confirmed(res, "c-ctg45", "cliente5", pkg, "CTG+45", 4, agent);
        confirmed(res, "c-axm20a", MARKER_USER, pkg, "AXM+20", 6, agent);
        confirmed(res, "c-axm20b", "cliente4", pkg, "AXM+20", 4, agent);   // la salida queda con 2 plazas
        confirmed(res, "c-let30", "cliente3", pkg, "LET+30", 2, agent);
        confirmed(res, "c-nva30", "cliente", pkg, "NVA+30", 2, agent);     // cancelar hoy: 100 %
        confirmed(res, "c-ctg11", "cliente", pkg, "CTG+11", 2, agent);     // cancelar hoy: 50 %
        confirmed(res, "c-mde6", "cliente", pkg, "MDE+6", 2, agent);       // cancelar hoy: 0 %
        confirmed(res, "c-adz6", "cliente2", pkg, "ADZ+6", 3, agent);      // cancelar hoy: 0 %
        confirmed(res, "c-smr20", "cliente2", pkg, "SMR+20", 2, agent);    // cancelar hoy: 100 %

        // Hotel asignado en algunas; las demás quedan como tarea del coordinador
        assignHotel(res, "c-smr30", hotel.get("SMR2"), coord);
        assignHotel(res, "c-ctg45", hotel.get("CTG"), coord);
        assignHotel(res, "c-axm20a", hotel.get("AXM"), coord);
        assignHotel(res, "c-axm20b", hotel.get("AXM"), coord);
        assignHotel(res, "c-let30", hotel.get("LET"), coord);
        assignHotel(res, "c-adz6", hotel.get("ADZ"), coord);

        // Guía y conductor: avisos para guia, guia2, guia3 y sus conductores
        crew("SMR+30", "guia3", "conductor3", coord);
        crew("AXM+20", "guia3", "conductor3", coord);
        crew("CTG+45", "guia2", "conductor2", coord);
        crew("LET+30", "guia", "conductor", coord);
        crew("ADZ+6", "guia", "conductor", coord);
        crew("MDE+6", "guia2", "conductor3", coord);

        // Rechazadas con motivo
        book(res, "r-adz11", "cliente5", pkg, "ADZ+11", 8);
        reject(res, "r-adz11", "No hay vuelos con 8 cupos juntos para esa fecha; te proponemos dividir el grupo en dos salidas.", agent);
        book(res, "r-let11", MARKER_USER, pkg, "LET+11", 1);
        reject(res, "r-let11", "Leticia exige la vacuna contra la fiebre amarilla 10 días antes del viaje; elige una salida posterior.", agent);

        // Canceladas: el contador ve reembolsos de 100 %, 50 % y 0 %
        confirmed(res, "x-ctg30", "cliente3", pkg, "CTG+30", 2, agent);
        cancel(res, "x-ctg30");                                           // 100 %
        confirmed(res, "x-smr11", "cliente4", pkg, "SMR+11", 3, agent);
        cancel(res, "x-smr11");                                           // 50 %
        confirmed(res, "x-nva6", "cliente5", pkg, "NVA+6", 2, agent);
        cancel(res, "x-nva6");                                            // 0 %
        confirmed(res, "x-adz20", MARKER_USER, pkg, "ADZ+20", 2, agent);
        cancel(res, "x-adz20");                                           // 100 %
        confirmed(res, "x-axm11", "cliente2", pkg, "AXM+11", 2, agent);
        cancel(res, "x-axm11");                                           // 50 %
        book(res, "x-let45", "cliente4", pkg, "LET+45", 2);
        cancel(res, "x-let45");                                           // pendiente: no aplica reembolso
        return res;
    }

    private void book(Map<String, Reservation> res, String id, String customer, Map<String, TourPackage> pkg,
                      String key, int travelers) {
        Departure d = dep.get(key);
        if (d == null) {
            failures.add(id + ": no existe la salida " + key);
            return;
        }
        TourPackage p = pkg.get(key.substring(0, 3));
        attempt("reserva " + id, () -> reservationService.request(u.get(customer),
                new ReservationService.RequestCommand(p.getId(), d.getDepartureDate(), travelers)))
                .ifPresent(r -> res.put(id, r));
    }

    private void confirmed(Map<String, Reservation> res, String id, String customer, Map<String, TourPackage> pkg,
                           String key, int travelers, AppUser agent) {
        book(res, id, customer, pkg, key, travelers);
        if (res.containsKey(id)) {
            attempt("confirmar " + id, () -> decisionService.confirm(res.get(id).getCode(), agent))
                    .ifPresentOrElse(r -> res.put(id, r), () -> res.remove(id));
        }
    }

    private void reject(Map<String, Reservation> res, String id, String reason, AppUser agent) {
        if (res.containsKey(id)) {
            attempt("rechazar " + id, () -> decisionService.reject(res.get(id).getCode(), reason, agent))
                    .ifPresent(r -> res.put(id, r));
        }
    }

    private void cancel(Map<String, Reservation> res, String id) {
        if (res.containsKey(id)) {
            Reservation r = res.get(id);
            attempt("cancelar " + id, () -> reservationService.cancel(r.getCode(), r.getCustomer()))
                    .ifPresent(c -> res.put(id, c));
        }
    }

    private void assignHotel(Map<String, Reservation> res, String id, Hotel hotel, AppUser coord) {
        if (res.containsKey(id) && hotel != null) {
            attempt("hotel " + id, () -> assignmentService.assignHotel(res.get(id).getCode(), hotel.getId(), coord))
                    .ifPresent(r -> res.put(id, r));
        }
    }

    private void crew(String key, String guide, String driver, AppUser coord) {
        Departure d = dep.get(key);
        if (d != null) {
            attempt("tripulación " + key, () -> assignmentService.assignCrew(d.getId(),
                    u.get(guide).getId(), u.get(driver).getId(), coord));
        }
    }

    // ------------------------------------------------------------------ soporte

    protected AppUser user(String username) {
        return u.get(username);
    }

    protected Departure departure(String key) {
        return dep.get(key);
    }

    /** Ejecuta un paso; si falla, lo anota y sigue. El log no lleva el mensaje (puede tener nombres: Ley 1581). */
    protected <T> Optional<T> attempt(String what, Supplier<T> step) {
        try {
            return Optional.ofNullable(step.get());
        } catch (RuntimeException e) {
            failures.add(what + ": " + e.getMessage());
            log.warn("Paso de datos extra omitido: {} ({})", what, e.getClass().getSimpleName());
            return Optional.empty();
        }
    }
}
