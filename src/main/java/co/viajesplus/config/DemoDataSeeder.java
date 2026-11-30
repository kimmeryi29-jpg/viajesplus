package co.viajesplus.config;

import co.viajesplus.adapter.persistence.*;
import co.viajesplus.application.*;
import co.viajesplus.domain.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Datos de demostración para la Review y el UAT. Las fechas se calculan desde hoy para que
 * siempre existan salidas a 3, 9, 16, 24 y 38 días (bordes de antelación y de reembolso).
 * Se crean a través de los casos de uso, así que también dejan auditoría y avisos reales.
 * Contraseña de todos los usuarios: viajes2026
 */
@Component
@Order(10)
@ConditionalOnProperty(name = "viajesplus.demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    public static final String DEMO_PASSWORD = "viajes2026";
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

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
    private final PasswordEncoder encoder;
    private final Clock clock;

    public DemoDataSeeder(AppUserRepository users, TourPackageRepository packages, DepartureRepository departures,
                          HotelRepository hotels, HotelAvailabilityService availabilityService,
                          ReservationService reservationService, DecisionService decisionService,
                          AssignmentService assignmentService, AccountingService accountingService,
                          ManagementService managementService, PasswordEncoder encoder, Clock clock) {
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
        this.encoder = encoder;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        String hash = encoder.encode(DEMO_PASSWORD);
        Map<String, AppUser> u = new HashMap<>();
        Object[][] people = {
                {"cliente", "Laura Gómez Restrepo", Role.CLIENTE},
                {"cliente2", "Andrés Pardo Lozano", Role.CLIENTE},
                {"asesor", "Camila Ortiz Peña", Role.ASESOR},
                {"agente", "Julián Becerra Mora", Role.AGENTE},
                {"proveedor", "Marta Salcedo Pinzón", Role.PROVEEDOR_HOTEL},
                {"proveedor2", "Ricardo Uribe Cano", Role.PROVEEDOR_HOTEL},
                {"coordinador", "Diana Castaño Ruiz", Role.COORDINADOR},
                {"guia", "Felipe Rincón Arias", Role.GUIA},
                {"guia2", "Natalia Vargas Toro", Role.GUIA},
                {"conductor", "Jhon Jairo Mesa", Role.CONDUCTOR},
                {"conductor2", "Óscar Duarte Gil", Role.CONDUCTOR},
                {"contador", "Patricia León Suárez", Role.CONTADOR},
                {"gerente", "Hernán Bueno Ramírez", Role.GERENTE},
                {"admin", "Sofía Jaimes Prada", Role.ADMIN},
        };
        for (Object[] p : people) {
            String username = (String) p[0];
            u.put(username, users.save(new AppUser(username, hash, (String) p[1],
                    username + "@demo.viajesplus.co", (Role) p[2])));
        }

        TourPackage ctg = packages.save(new TourPackage("CTG-01", "Cartagena colonial", "Cartagena", "CTG", "Caribe",
                "Ciudad amurallada, Getsemaní al atardecer y un día en las Islas del Rosario.",
                new BigDecimal("1200000"), 4,
                """
                Llegada, traslado al hotel y caminata por el Centro Histórico
                Islas del Rosario en lancha, almuerzo en playa
                Castillo de San Felipe y tarde libre en Getsemaní
                Desayuno y traslado al aeropuerto Rafael Núñez"""));
        TourPackage adz = packages.save(new TourPackage("ADZ-01", "San Andrés, mar de siete colores", "San Andrés", "ADZ",
                "Caribe insular", "Vuelta a la isla, Johnny Cay y careteo en el Acuario.",
                new BigDecimal("1850000"), 5,
                """
                Llegada y tarde en Spratt Bight
                Vuelta a la isla: La Piscinita, Hoyo Soplador y San Luis
                Johnny Cay y el Acuario
                Día libre o buceo opcional
                Traslado al aeropuerto Gustavo Rojas Pinilla"""));
        TourPackage smr = packages.save(new TourPackage("SMR-01", "Tayrona y Santa Marta", "Santa Marta", "SMR", "Caribe",
                "Parque Tayrona por Cañaveral, Minca y el centro histórico de Santa Marta.",
                new BigDecimal("1350000"), 4,
                """
                Llegada, centro histórico y bahía de Santa Marta
                Parque Tayrona: Arrecifes y Cabo San Juan
                Minca: cascada de Marinka y finca cafetera
                Traslado al aeropuerto Simón Bolívar"""));
        TourPackage axm = packages.save(new TourPackage("AXM-01", "Eje Cafetero: Salento y Cocora", "Eje Cafetero", "AXM",
                "Andina", "Palmas de cera en el Valle de Cocora, Salento y una finca de café.",
                new BigDecimal("890000"), 3,
                """
                Llegada a Armenia, traslado a Salento y calle Real
                Valle de Cocora a pie y tarde en una finca cafetera
                Filandia y traslado al aeropuerto El Edén"""));
        TourPackage let = packages.save(new TourPackage("LET-01", "Amazonas: Leticia y Puerto Nariño", "Leticia", "LET",
                "Amazonía", "Río Amazonas, delfines rosados en Puerto Nariño y la triple frontera.",
                new BigDecimal("2400000"), 5,
                """
                Llegada a Leticia y Parque Santander al atardecer
                Navegación a Puerto Nariño y lago de Tarapoto
                Caminata por la selva con guía local
                Isla de los Micos y triple frontera
                Traslado al aeropuerto Alfredo Vásquez Cobo"""));
        TourPackage nva = packages.save(new TourPackage("NVA-01", "Desierto de la Tatacoa", "Tatacoa", "NVA",
                "Andina", "Laberintos rojos de El Cuzco, piscina de Los Hoyos y noche de observación astronómica.",
                new BigDecimal("780000"), 3,
                """
                Salida en bus desde Bogotá y llegada a Villavieja
                Desierto rojo, desierto gris y observatorio por la noche
                Museo paleontológico y regreso a Bogotá"""));
        TourPackage mde = packages.save(new TourPackage("MDE-01", "Medellín y Guatapé", "Medellín", "MDE", "Andina",
                "Comuna 13, metrocable y la Piedra del Peñol sobre el embalse de Guatapé.",
                new BigDecimal("950000"), 3,
                """
                Llegada, Comuna 13 y Pueblito Paisa
                Guatapé y Piedra del Peñol
                Plaza Botero y traslado al aeropuerto José María Córdova"""));

        LocalDate today = LocalDate.now(clock);
        String airport = "Aeropuerto El Dorado, muelle nacional, puerta 5";
        Map<String, Departure> dep = new HashMap<>();
        for (TourPackage p : List.of(ctg, adz, smr, axm, let, nva, mde)) {
            boolean byRoad = p == nva;
            String meeting = byRoad ? "Terminal del Sur, Bogotá, plataforma 2" : airport;
            int[] offsets = {3, 9, 16, 24, 38};
            int[] capacities = {12, 16, 20, 14, 18};
            for (int i = 0; i < offsets.length; i++) {
                LocalTime time = byRoad ? LocalTime.of(5, 30) : LocalTime.of(6 + i, i % 2 == 0 ? 0 : 30);
                Departure d = departures.save(new Departure(p, today.plusDays(offsets[i]), time, meeting, capacities[i]));
                dep.put(p.getIata() + "+" + offsets[i], d);
            }
        }

        AppUser prov = u.get("proveedor");
        AppUser prov2 = u.get("proveedor2");
        Hotel hCtg1 = hotels.save(new Hotel("Casa Lorenzo Getsemaní", "Cartagena", "Calle del Guerrero 29-14", 4, prov));
        Hotel hCtg2 = hotels.save(new Hotel("Hotel Bocagrande Mar", "Cartagena", "Carrera 1 # 6-80, Bocagrande", 3, prov));
        Hotel hAdz = hotels.save(new Hotel("Posada Spratt Bight", "San Andrés", "Avenida Colombia 3-21", 3, prov));
        Hotel hSmr = hotels.save(new Hotel("Hotel Rodadero Azul", "Santa Marta", "Carrera 2 # 11-40, El Rodadero", 3, prov));
        Hotel hAxm = hotels.save(new Hotel("Finca El Mirador de Salento", "Eje Cafetero", "Vereda Palestina, km 2", 4, prov2));
        Hotel hLet = hotels.save(new Hotel("Maloca Lodge Leticia", "Leticia", "Calle 8 # 10-35", 3, prov2));
        Hotel hNva = hotels.save(new Hotel("Estadero Los Cardones", "Tatacoa", "Vía Villavieja–El Cuzco, km 4", 2, prov2));
        Hotel hMde = hotels.save(new Hotel("Hotel Laureles 70", "Medellín", "Circular 1 # 70-12", 4, prov2));

        // Disponibilidad confirmada en casi todas las salidas; LET+38 y MDE+9 quedan sin confirmar (demo de SIN_DISPONIBILIDAD).
        Map<Hotel, AppUser> owners = Map.of(hCtg1, prov, hCtg2, prov, hAdz, prov, hSmr, prov,
                hAxm, prov2, hLet, prov2, hNva, prov2, hMde, prov2);
        Map<String, Hotel> byIata = Map.of("CTG", hCtg1, "ADZ", hAdz, "SMR", hSmr, "AXM", hAxm,
                "LET", hLet, "NVA", hNva, "MDE", hMde);
        Map<String, BigDecimal> rates = Map.of("CTG", new BigDecimal("380000"), "ADZ", new BigDecimal("320000"),
                "SMR", new BigDecimal("260000"), "AXM", new BigDecimal("240000"), "LET", new BigDecimal("290000"),
                "NVA", new BigDecimal("150000"), "MDE", new BigDecimal("270000"));
        dep.forEach((key, d) -> {
            String iata = key.substring(0, 3);
            boolean confirmed = !key.equals("LET+38") && !key.equals("MDE+9");
            Hotel h = byIata.get(iata);
            availabilityService.report(owners.get(h), new HotelAvailabilityService.ReportCommand(
                    h.getId(), d.getId(), d.getCapacity(), rates.get(iata), confirmed));
        });
        for (String key : List.of("CTG+16", "CTG+24")) {
            Departure d = dep.get(key);
            availabilityService.report(prov, new HotelAvailabilityService.ReportCommand(
                    hCtg2.getId(), d.getId(), 10, new BigDecimal("290000"), true));
        }

        AppUser laura = u.get("cliente");
        AppUser andres = u.get("cliente2");
        AppUser agent = u.get("agente");
        AppUser coord = u.get("coordinador");

        // Pendientes en la bandeja del agente (ordenadas por salida)
        request(laura, ctg, dep.get("CTG+16"), 3);                                   // $3.600.000 (AC-002.1)
        request(andres, axm, dep.get("AXM+3"), 4);                                   // a 3 días: ANTELACION_INSUFICIENTE
        request(andres, let, dep.get("LET+38"), 2);                                  // sin hotel confirmado: SIN_DISPONIBILIDAD
        request(laura, smr, dep.get("SMR+24"), 2);                                   // lista para confirmar

        // Confirmada, con hotel, guía y conductor
        Reservation adzRes = request(laura, adz, dep.get("ADZ+24"), 2);
        decisionService.confirm(adzRes.getCode(), agent);
        assignmentService.assignHotel(adzRes.getCode(), hAdz.getId(), coord);
        assignmentService.assignCrew(dep.get("ADZ+24").getId(), u.get("guia").getId(), u.get("conductor").getId(), coord);
        assignmentService.assignCrew(dep.get("CTG+16").getId(), u.get("guia2").getId(), u.get("conductor2").getId(), coord);

        // Confirmada sin hotel todavía (tarea del coordinador)
        Reservation ctgRes = request(andres, ctg, dep.get("CTG+24"), 3);
        decisionService.confirm(ctgRes.getCode(), agent);

        // Rechazada con motivo
        Reservation mdeRes = request(andres, mde, dep.get("MDE+16"), 1);
        decisionService.reject(mdeRes.getCode(),
                "El paquete de Medellín para esa fecha es solo para grupos de dos o más viajeros.", agent);

        // Canceladas con reembolso (CR-001): 50 % a 9 días y 100 % a 24 días
        Reservation smrRes = request(laura, smr, dep.get("SMR+9"), 2);
        decisionService.confirm(smrRes.getCode(), agent);
        reservationService.cancel(smrRes.getCode(), laura);

        Reservation nvaRes = request(andres, nva, dep.get("NVA+24"), 2);
        decisionService.confirm(nvaRes.getCode(), agent);
        reservationService.cancel(nvaRes.getCode(), andres);

        // HU-46/47: San Andrés pagada en dos abonos y facturada; Cartagena con un abono y saldo pendiente
        AppUser accountant = u.get("contador");
        accountingService.recordPayment(adzRes.getCode(), new AccountingService.PaymentCommand(
                new BigDecimal("1850000"), PaymentMethod.TRANSFERENCIA, "TRX-50211", today.minusDays(2)), accountant);
        accountingService.recordPayment(adzRes.getCode(), new AccountingService.PaymentCommand(
                new BigDecimal("1850000"), PaymentMethod.PSE, "PSE-883104", today), accountant);
        accountingService.issueInvoice(adzRes.getCode(), accountant);
        accountingService.recordPayment(ctgRes.getCode(), new AccountingService.PaymentCommand(
                new BigDecimal("1000000"), PaymentMethod.TARJETA, null, today), accountant);

        // HU-48: el reembolso del 100 % ya se pagó; el del 50 % sigue pendiente
        accountingService.markRefundPaid(nvaRes.getCode(), accountant);

        // HU-49: el asesor propone un descuento que espera al Gerente
        Reservation smrPending = reservationService.mine(laura).stream()
                .filter(r -> r.getStatus() == ReservationStatus.PENDIENTE
                        && r.getDeparture().getTourPackage().getId().equals(smr.getId()))
                .findFirst().orElseThrow();
        managementService.proposeDiscount(smrPending.getCode(), new BigDecimal("10"),
                "Pareja que viajó con nosotros a Cartagena el año pasado; pide un precio especial para repetir.", u.get("asesor"));

        log.info("Datos de demostración creados: {} usuarios, {} paquetes, {} salidas", users.count(),
                packages.count(), departures.count());
    }

    private Reservation request(AppUser customer, TourPackage p, Departure d, int travelers) {
        return reservationService.request(customer,
                new ReservationService.RequestCommand(p.getId(), d.getDepartureDate(), travelers));
    }
}
