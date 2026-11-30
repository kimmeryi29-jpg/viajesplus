package co.viajesplus.api;

import co.viajesplus.adapter.persistence.*;
import co.viajesplus.application.NotificationService;
import co.viajesplus.domain.model.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de aceptación de la API contra H2 (modo PostgreSQL) con las migraciones Flyway reales.
 * Cada prueba cita el criterio de aceptación que verifica (matriz de trazabilidad, T018).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ExtendWith(OutputCaptureExtension.class)
class ReservationApiIT {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AppUserRepository users;
    @Autowired TourPackageRepository packages;
    @Autowired DepartureRepository departures;
    @Autowired HotelRepository hotels;
    @Autowired HotelAvailabilityRepository availability;
    @Autowired ReservationRepository reservations;
    @Autowired AuditEntryRepository auditEntries;
    @Autowired NotificationRepository notifications;
    @Autowired NotificationService notificationService;
    @Autowired PasswordEncoder encoder;
    @Autowired Clock clock;

    Fixtures fx;
    AppUser cliente, cliente2, agente, coordinador, guia, guia2, conductor, contador, gerente;

    @BeforeEach
    void setUp() {
        fx = new Fixtures(users, packages, departures, hotels, availability, encoder, clock);
        cliente = fx.user("cliente_t", Role.CLIENTE);
        cliente2 = fx.user("cliente2_t", Role.CLIENTE);
        agente = fx.user("agente_t", Role.AGENTE);
        coordinador = fx.user("coordinador_t", Role.COORDINADOR);
        guia = fx.user("guia_t", Role.GUIA);
        guia2 = fx.user("guia2_t", Role.GUIA);
        conductor = fx.user("conductor_t", Role.CONDUCTOR);
        contador = fx.user("contador_t", Role.CONTADOR);
        gerente = fx.user("gerente_t", Role.GERENTE);
    }

    // ------------------------------------------------------------------ helpers


    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder auth(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder rb, AppUser u) {
        return rb.with(httpBasic(u.getUsername(), Fixtures.PASSWORD));
    }

    private String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    private String request(AppUser customer, Departure d, int travelers) throws Exception {
        String res = mvc.perform(auth(post("/api/v1/reservations"), customer).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("packageId", d.getTourPackage().getId(),
                                "departureDate", d.getDepartureDate().toString(), "travelers", travelers))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("code").asText();
    }

    private String confirmed(AppUser customer, Departure d, int travelers) throws Exception {
        String code = request(customer, d, travelers);
        mvc.perform(auth(post("/api/v1/reservations/{c}/confirm", code), agente)).andExpect(status().isOk());
        return code;
    }

    // ------------------------------------------------------------------ PBI-02 · acceso y roles

    @Nested
    @DisplayName("Acceso y roles (HU-06, HU-07 · REQ-VIA-012)")
    class Access {

        @Test
        @DisplayName("AC-012.1: sin credenciales responde 401")
        void noCredentials() throws Exception {
            mvc.perform(get("/api/v1/packages")).andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("AC-012.1: con credenciales inválidas responde 401")
        void wrongPassword() throws Exception {
            mvc.perform(get("/api/v1/me").with(httpBasic("cliente_t", "otra"))).andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("HU-06: con credenciales válidas entra y ve su rol")
        void validCredentials() throws Exception {
            mvc.perform(auth(get("/api/v1/me"), cliente)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value("CLIENTE"));
        }

        @Test
        @DisplayName("AC-012.2 / HU-07: un Cliente que intenta confirmar recibe 403")
        void clientCannotConfirm() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            fx.hotelFor(d, 10, true);
            String code = request(cliente, d, 1);
            mvc.perform(auth(post("/api/v1/reservations/{c}/confirm", code), cliente)).andExpect(status().isForbidden());
        }
    }

    // ------------------------------------------------------------------ PBI-03 · HU1

    @Nested
    @DisplayName("Solicitud de reserva (HU1 · REQ-VIA-001/002/003)")
    class RequestReservation {

        @Test
        @DisplayName("AC-002.1: cotizar $1.200.000 × 3 = $3.600.000")
        void quote() throws Exception {
            TourPackage p = fx.tourPackage("1200000");
            mvc.perform(auth(get("/api/v1/packages/{id}/quote", p.getId()).param("travelers", "3"), cliente))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(3600000.0));
        }

        @Test
        @DisplayName("HU-12: el asesor cotiza con la misma regla")
        void advisorQuotes() throws Exception {
            AppUser asesor = fx.user("asesor_t", Role.ASESOR);
            TourPackage p = fx.tourPackage("1200000");
            mvc.perform(auth(get("/api/v1/packages/{id}/quote", p.getId()).param("travelers", "3"), asesor))
                    .andExpect(jsonPath("$.total").value(3600000.0));
        }

        @Test
        @DisplayName("AC-001.1: la solicitud válida queda PENDIENTE")
        void validRequestIsPending() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1200000"), 20, 10);
            String code = request(cliente, d, 3);
            Reservation r = reservations.findByCode(code).orElseThrow();
            assertThat(r.getStatus()).isEqualTo(ReservationStatus.PENDIENTE);
            assertThat(r.getTotalAmount()).isEqualByComparingTo("3600000");
            assertThat(departures.findById(d.getId()).orElseThrow().getSeatsHeld()).isEqualTo(3);
        }

        @Test
        @DisplayName("AC-003.1: sin fecha de salida responde 422 e indica el campo")
        void missingDate() throws Exception {
            TourPackage p = fx.tourPackage("1200000");
            mvc.perform(auth(post("/api/v1/reservations"), cliente).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("packageId", p.getId(), "travelers", 2))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("DATOS_INVALIDOS"))
                    .andExpect(jsonPath("$.errors[0].field").value("departureDate"));
        }

        @Test
        @DisplayName("AC-003.1: con 0 viajeros responde 422 e indica el campo")
        void zeroTravelers() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1200000"), 20, 10);
            mvc.perform(auth(post("/api/v1/reservations"), cliente).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("packageId", d.getTourPackage().getId(),
                                    "departureDate", d.getDepartureDate().toString(), "travelers", 0))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[0].field").value("travelers"));
        }

        @Test
        @DisplayName("HU-15: el cliente ve solo sus reservas; la de otro cliente responde 403")
        void onlyOwnReservations() throws Exception {
            Departure d = fx.departure(fx.tourPackage("500000"), 20, 10);
            String mine = request(cliente, d, 1);
            mvc.perform(auth(get("/api/v1/reservations/{c}", mine), cliente2)).andExpect(status().isForbidden());
            mvc.perform(auth(get("/api/v1/reservations/{c}", mine), cliente)).andExpect(status().isOk());
        }

        @Test
        @DisplayName("HU-22 / AC-004.3: las PENDIENTE también ocupan cupo")
        void pendingHoldsSeats() throws Exception {
            Departure d = fx.departure(fx.tourPackage("500000"), 20, 3);
            request(cliente, d, 2);
            mvc.perform(auth(post("/api/v1/reservations"), cliente2).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("packageId", d.getTourPackage().getId(),
                                    "departureDate", d.getDepartureDate().toString(), "travelers", 2))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("CUPO_INSUFICIENTE"));
        }
    }

    // ------------------------------------------------------------------ PBI-04 · HU2

    @Nested
    @DisplayName("Decisión de la reserva (HU2 · REQ-VIA-004 a 008)")
    class Decide {

        @Test
        @DisplayName("HU-16: la bandeja muestra solo PENDIENTE de la salida más cercana a la más lejana")
        void inboxOrderedByDeparture() throws Exception {
            TourPackage p = fx.tourPackage("400000");
            String far = request(cliente, fx.departure(p, 40, 10), 1);
            String near = request(cliente, fx.departure(p, 8, 10), 1);
            String body = mvc.perform(auth(get("/api/v1/reservations/pending"), agente))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            List<String> codes = json.readTree(body).findValuesAsText("code");
            assertThat(codes).contains(near, far);
            assertThat(codes.indexOf(near)).isLessThan(codes.indexOf(far));
            assertThat(json.readTree(body).findValuesAsText("status")).containsOnly("PENDIENTE");
        }

        @Test
        @DisplayName("AC-007.1 / HU-17: confirma y el cupo confirmado baja en el número de viajeros")
        void confirm() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1200000"), 20, 10);
            fx.hotelFor(d, 10, true);
            String code = request(cliente, d, 3);
            mvc.perform(auth(post("/api/v1/reservations/{c}/confirm", code), agente))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMADA"));
            assertThat(departures.findById(d.getId()).orElseThrow().getSeatsConfirmed()).isEqualTo(3);
        }

        @Test
        @DisplayName("AC-004.1: sin cupo responde CUPO_INSUFICIENTE")
        void noSeats() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 4);
            fx.hotelFor(d, 10, true);
            confirmed(cliente, d, 2);
            String code = request(cliente2, d, 2);
            // El bus cambia por uno más pequeño: quedan 3 plazas y ya hay 2 confirmadas
            mvc.perform(auth(patch("/api/v1/departures/{id}/capacity", d.getId()), coordinador)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"capacity\":3}")).andExpect(status().isOk());
            mvc.perform(auth(post("/api/v1/reservations/{c}/confirm", code), agente))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("CUPO_INSUFICIENTE"));
        }

        @Test
        @DisplayName("AC-004.2: con el cupo exacto sí confirma")
        void exactSeats() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 4);
            fx.hotelFor(d, 10, true);
            confirmed(cliente, d, 2);
            confirmed(cliente2, d, 2);
            assertThat(departures.findById(d.getId()).orElseThrow().getSeatsConfirmed()).isEqualTo(4);
        }

        @Test
        @DisplayName("AC-005.1: a 4 días responde ANTELACION_INSUFICIENTE")
        void fourDays() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 4, 10);
            fx.hotelFor(d, 10, true);
            String code = request(cliente, d, 1);
            mvc.perform(auth(post("/api/v1/reservations/{c}/confirm", code), agente))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("ANTELACION_INSUFICIENTE"));
        }

        @Test
        @DisplayName("AC-005.2: a 5 días sí confirma")
        void fiveDays() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 5, 10);
            fx.hotelFor(d, 10, true);
            confirmed(cliente, d, 1);
        }

        @Test
        @DisplayName("AC-006.1: sin disponibilidad del proveedor responde SIN_DISPONIBILIDAD")
        void noHotel() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            fx.hotelFor(d, 10, false);   // informada pero sin confirmar
            String code = request(cliente, d, 1);
            mvc.perform(auth(post("/api/v1/reservations/{c}/confirm", code), agente))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("SIN_DISPONIBILIDAD"));
        }

        @Test
        @DisplayName("AC-006.2: el proveedor confirma su disponibilidad y entonces sí se confirma")
        void providerReportsAvailability() throws Exception {
            AppUser provider = fx.user("proveedor_t", Role.PROVEEDOR_HOTEL);
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            Hotel h = hotels.save(new Hotel("Hotel AC-006.2", d.getTourPackage().getDestination(), "Calle 2", 3, provider));
            String code = request(cliente, d, 2);
            mvc.perform(auth(put("/api/v1/hotel-availability"), provider).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("hotelId", h.getId(), "departureId", d.getId(), "guestCapacity", 6,
                                    "ratePerNight", 250000, "confirmed", true))))
                    .andExpect(status().isOk());
            mvc.perform(auth(post("/api/v1/reservations/{c}/confirm", code), agente)).andExpect(status().isOk());
        }

        @Test
        @DisplayName("AC-008.1: rechazar sin motivo responde 422 MOTIVO_REQUERIDO")
        void rejectWithoutReason() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            String code = request(cliente, d, 1);
            mvc.perform(auth(post("/api/v1/reservations/{c}/reject", code), agente)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"  \"}"))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("MOTIVO_REQUERIDO"));
        }

        @Test
        @DisplayName("AC-008.2: con motivo queda RECHAZADA y libera el cupo apartado")
        void rejectWithReason() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            String code = request(cliente, d, 2);
            mvc.perform(auth(post("/api/v1/reservations/{c}/reject", code), agente)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"No hay vuelos ese día\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("RECHAZADA"))
                    .andExpect(jsonPath("$.rejectionReason").value("No hay vuelos ese día"));
            assertThat(departures.findById(d.getId()).orElseThrow().getSeatsHeld()).isZero();
        }

        @Test
        @DisplayName("HU-23 / NFR-VIA-003: el cliente recibe el aviso de la decisión en el siguiente despacho")
        void customerIsNotified() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            fx.hotelFor(d, 10, true);
            String code = confirmed(cliente, d, 1);
            notificationService.dispatchPending();
            assertThat(notificationService.inbox(cliente))
                    .anySatisfy(n -> assertThat(n.getSubject()).contains(code).contains("confirmada"));
        }
    }

    // ------------------------------------------------------------------ HU-09 · concurrencia

    @Test
    @DisplayName("HU-09 / RN-03: dos confirmaciones al mismo tiempo por la última plaza: solo una se guarda")
    void concurrentConfirmationsForLastSeat() throws Exception {
        Departure d = fx.departure(fx.tourPackage("1000000"), 20, 2);
        fx.hotelFor(d, 10, true);
        String a = request(cliente, d, 1);
        String b = request(cliente2, d, 1);
        // Un ajuste deja una sola plaza confirmable para las dos solicitudes pendientes
        mvc.perform(auth(patch("/api/v1/departures/{id}/capacity", d.getId()), coordinador)
                .contentType(MediaType.APPLICATION_JSON).content("{\"capacity\":1}")).andExpect(status().isOk());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = List.of(a, b).stream().map(code -> pool.submit(() -> {
            start.await();
            return mvc.perform(auth(post("/api/v1/reservations/{c}/confirm", code), agente))
                    .andReturn().getResponse().getStatus();
        })).toList();
        start.countDown();
        List<Integer> statuses = new java.util.ArrayList<>();
        for (Future<Integer> f : results) statuses.add(f.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        // Gana exactamente una; la otra recibe CUPO_INSUFICIENTE (422) o, si chocó en la misma fila, 409
        assertThat(statuses).filteredOn(s -> s == 200).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 422 || s == 409).hasSize(1);
        assertThat(departures.findById(d.getId()).orElseThrow().getSeatsConfirmed()).isEqualTo(1);
    }

    // ------------------------------------------------------------------ PBI-05 · HU3

    @Nested
    @DisplayName("Asignación de hotel y tour (HU3 · REQ-VIA-009)")
    class Assign {

        @Test
        @DisplayName("AC-009.1: a una reserva PENDIENTE no se le asigna hotel (422)")
        void hotelOnlyForConfirmed() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            Hotel h = fx.hotelFor(d, 10, true);
            String code = request(cliente, d, 1);
            mvc.perform(auth(post("/api/v1/reservations/{c}/hotel", code), coordinador)
                            .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("hotelId", h.getId()))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("ESTADO_INVALIDO"));
        }

        @Test
        @DisplayName("HU-24/25: a una CONFIRMADA se asigna un hotel con disponibilidad confirmada; sin confirmar no")
        void hotelNeedsConfirmedAvailability() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            Hotel ok = fx.hotelFor(d, 10, true);
            Hotel tentative = fx.hotelFor(d, 10, false);
            String code = confirmed(cliente, d, 2);
            mvc.perform(auth(post("/api/v1/reservations/{c}/hotel", code), coordinador)
                            .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("hotelId", tentative.getId()))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("HOTEL_NO_DISPONIBLE"));
            mvc.perform(auth(post("/api/v1/reservations/{c}/hotel", code), coordinador)
                            .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("hotelId", ok.getId()))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hotel").value(ok.getName()));
        }

        @Test
        @DisplayName("AC-009.2: el mismo guía en dos salidas la misma fecha responde 422 CRUCE_GUIA")
        void guideClash() throws Exception {
            Departure first = fx.departure(fx.tourPackage("1000000"), 30, 10);
            Departure second = fx.departure(fx.tourPackage("1000000"), 30, 10);
            mvc.perform(auth(put("/api/v1/departures/{id}/crew", first.getId()), coordinador)
                            .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("guideId", guia.getId()))))
                    .andExpect(status().isOk());
            mvc.perform(auth(put("/api/v1/departures/{id}/crew", second.getId()), coordinador)
                            .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("guideId", guia.getId()))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("CRUCE_GUIA"));
        }

        @Test
        @DisplayName("AC-009.3: el mismo conductor en dos salidas la misma fecha responde 422 CRUCE_CONDUCTOR")
        void driverClash() throws Exception {
            Departure first = fx.departure(fx.tourPackage("1000000"), 31, 10);
            Departure second = fx.departure(fx.tourPackage("1000000"), 31, 10);
            mvc.perform(auth(put("/api/v1/departures/{id}/crew", first.getId()), coordinador)
                            .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("driverId", conductor.getId()))))
                    .andExpect(status().isOk());
            mvc.perform(auth(put("/api/v1/departures/{id}/crew", second.getId()), coordinador)
                            .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("driverId", conductor.getId()))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("CRUCE_CONDUCTOR"));
        }

        @Test
        @DisplayName("HU-29/30: el guía y el conductor reciben aviso con fecha, hora y punto de salida")
        void crewIsNotified() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 33, 10);
            mvc.perform(auth(put("/api/v1/departures/{id}/crew", d.getId()), coordinador)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body(Map.of("guideId", guia2.getId(), "driverId", conductor.getId())))).andExpect(status().isOk());
            notificationService.dispatchPending();
            assertThat(notificationService.inbox(conductor))
                    .anySatisfy(n -> assertThat(n.getBody()).contains("06:00").contains("Aeropuerto El Dorado"));
        }
    }

    // ------------------------------------------------------------------ PBI-06 + PBI-09 · HU4 y CR-001

    @Nested
    @DisplayName("Cancelación con reembolso (HU4, CR-001 · REQ-VIA-010, 013)")
    class Cancel {

        @Test
        @DisplayName("AC-010.1: queda CANCELADA, el cupo se recupera y se audita")
        void cancelReleasesSeats() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1200000"), 19, 10);
            fx.hotelFor(d, 10, true);
            String code = confirmed(cliente, d, 3);
            mvc.perform(auth(post("/api/v1/reservations/{c}/cancel", code), cliente))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELADA"))
                    .andExpect(jsonPath("$.refundPercent").value(100.0))
                    .andExpect(jsonPath("$.refundAmount").value(3600000.0));
            Departure after = departures.findById(d.getId()).orElseThrow();
            assertThat(after.getSeatsHeld()).isZero();
            assertThat(after.getSeatsConfirmed()).isZero();
        }

        @Test
        @DisplayName("AC-013.2: a 10 días el reembolso es 50 %")
        void halfRefund() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1200000"), 10, 10);
            fx.hotelFor(d, 10, true);
            String code = confirmed(cliente, d, 3);
            mvc.perform(auth(post("/api/v1/reservations/{c}/cancel", code), cliente))
                    .andExpect(jsonPath("$.refundPercent").value(50.0))
                    .andExpect(jsonPath("$.refundAmount").value(1800000.0));
        }

        @Test
        @DisplayName("AC-013.3: a 6 días el reembolso es 0 % y la reserva igual se cancela")
        void noRefund() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1200000"), 6, 10);
            fx.hotelFor(d, 10, true);
            String code = confirmed(cliente, d, 1);
            mvc.perform(auth(post("/api/v1/reservations/{c}/cancel", code), cliente))
                    .andExpect(jsonPath("$.status").value("CANCELADA"))
                    .andExpect(jsonPath("$.refundPercent").value(0.0));
        }

        @Test
        @DisplayName("AC-010.2: con la fecha de salida cumplida responde 422 SALIDA_CUMPLIDA")
        void departureReached() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1200000"), 1, 10);
            String code = request(cliente, d, 1);
            // La salida llega: se mueve la fecha a hoy directamente en la base
            Departure today = departures.findById(d.getId()).orElseThrow();
            org.springframework.test.util.ReflectionTestUtils.setField(today, "departureDate", LocalDate.now(clock));
            departures.saveAndFlush(today);
            mvc.perform(auth(post("/api/v1/reservations/{c}/cancel", code), cliente))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("SALIDA_CUMPLIDA"));
        }

        @Test
        @DisplayName("Solo el dueño cancela: otro cliente recibe 403")
        void onlyOwnerCancels() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1200000"), 20, 10);
            String code = request(cliente, d, 1);
            mvc.perform(auth(post("/api/v1/reservations/{c}/cancel", code), cliente2)).andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HU-36: el contador ve porcentaje, monto y fecha del reembolso")
        void accountantSeesRefund() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1200000"), 12, 10);
            fx.hotelFor(d, 10, true);
            String code = confirmed(cliente, d, 2);
            mvc.perform(auth(post("/api/v1/reservations/{c}/cancel", code), cliente)).andExpect(status().isOk());
            String body = mvc.perform(auth(get("/api/v1/refunds"), contador)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            JsonNode mine = null;
            for (JsonNode n : json.readTree(body)) if (n.get("code").asText().equals(code)) mine = n;
            assertThat(mine).isNotNull();
            assertThat(mine.get("refundPercent").asDouble()).isEqualTo(50.0);
            assertThat(mine.get("refundAmount").asDouble()).isEqualTo(1200000.0);
            assertThat(mine.get("cancelledAt").isNull()).isFalse();
        }
    }

    // ------------------------------------------------------------------ REQ-VIA-011 · auditoría

    @Test
    @DisplayName("AC-011.1 / HU-08: crear, confirmar, rechazar y cancelar generan registro de auditoría")
    void auditTrail() throws Exception {
        Departure d = fx.departure(fx.tourPackage("700000"), 20, 10);
        fx.hotelFor(d, 10, true);
        String confirmedCode = confirmed(cliente, d, 1);
        mvc.perform(auth(post("/api/v1/reservations/{c}/cancel", confirmedCode), cliente)).andExpect(status().isOk());
        String rejectedCode = request(cliente, d, 1);
        mvc.perform(auth(post("/api/v1/reservations/{c}/reject", rejectedCode), agente)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Sin vuelos\"}")).andExpect(status().isOk());

        String trail = mvc.perform(auth(get("/api/v1/reservations/{c}/audit", confirmedCode), gerente))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(trail).findValuesAsText("action")).containsExactly("CREAR", "CONFIRMAR", "CANCELAR");
        assertThat(json.readTree(trail).findValuesAsText("actor")).containsExactly("cliente_t", "agente_t", "cliente_t");

        String rejected = mvc.perform(auth(get("/api/v1/reservations/{c}/audit", rejectedCode), gerente))
                .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(rejected).findValuesAsText("action")).containsExactly("CREAR", "RECHAZAR");

        mvc.perform(auth(get("/api/v1/reservations/{c}/audit", confirmedCode), cliente)).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ NFR-VIA-004 · Ley 1581

    @Test
    @DisplayName("HU-40: los logs no contienen nombre ni correo del cliente")
    void logsWithoutPersonalData(CapturedOutput output) throws Exception {
        Departure d = fx.departure(fx.tourPackage("700000"), 20, 10);
        fx.hotelFor(d, 10, true);
        String code = confirmed(cliente, d, 1);
        mvc.perform(auth(post("/api/v1/reservations/{c}/cancel", code), cliente)).andExpect(status().isOk());
        notificationService.dispatchPending();
        assertThat(output.getAll()).doesNotContain(cliente.getEmail()).doesNotContain(cliente.getFullName());
    }

    // ------------------------------------------------------------------ PBI-08 · HU5 (extendido)

    @Test
    @DisplayName("AC-014.1 / AC-015.1: el guía ve su salida; la salida de otro guía responde 403")
    void itineraryOnlyForAssignedGuide() throws Exception {
        Departure d = fx.departure(fx.tourPackage("700000"), 35, 10);
        mvc.perform(auth(put("/api/v1/departures/{id}/crew", d.getId()), coordinador)
                .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("guideId", guia.getId())))).andExpect(status().isOk());
        mvc.perform(auth(get("/api/v1/tours/{id}/itinerary", d.getId()), guia))
                .andExpect(status().isOk()).andExpect(jsonPath("$.days.length()").value(4));
        mvc.perform(auth(get("/api/v1/tours/{id}/itinerary", d.getId()), guia2)).andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/v1/tours/{id}/incidents", d.getId()), guia)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"Retraso de 30 minutos\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.at").isNotEmpty());
    }
}
