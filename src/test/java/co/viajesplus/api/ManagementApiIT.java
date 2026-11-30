package co.viajesplus.api;

import co.viajesplus.adapter.persistence.*;
import co.viajesplus.domain.model.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Aceptación de HU-46 a HU-53 por la API. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class ManagementApiIT {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AppUserRepository users;
    @Autowired TourPackageRepository packages;
    @Autowired DepartureRepository departures;
    @Autowired HotelRepository hotels;
    @Autowired HotelAvailabilityRepository availability;
    @Autowired ReservationRepository reservations;
    @Autowired AuditEntryRepository auditEntries;
    @Autowired PasswordEncoder encoder;
    @Autowired Clock clock;

    Fixtures fx;
    AppUser cliente, agente, asesor, contador, gerente, admin;

    @BeforeEach
    void setUp() {
        fx = new Fixtures(users, packages, departures, hotels, availability, encoder, clock);
        cliente = fx.user("cliente_m", Role.CLIENTE);
        agente = fx.user("agente_m", Role.AGENTE);
        asesor = fx.user("asesor_m", Role.ASESOR);
        contador = fx.user("contador_m", Role.CONTADOR);
        gerente = fx.user("gerente_m", Role.GERENTE);
        admin = fx.user("admin_m", Role.ADMIN);
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder rb, AppUser u) {
        return rb.with(httpBasic(u.getUsername(), Fixtures.PASSWORD));
    }

    private String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    private String request(Departure d, int travelers) throws Exception {
        String res = mvc.perform(as(post("/api/v1/reservations"), cliente).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("packageId", d.getTourPackage().getId(),
                                "departureDate", d.getDepartureDate().toString(), "travelers", travelers))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("code").asText();
    }

    private String confirmed(String price, int days, int travelers) throws Exception {
        Departure d = fx.departure(fx.tourPackage(price), days, 10);
        fx.hotelFor(d, 10, true);
        String code = request(d, travelers);
        mvc.perform(as(post("/api/v1/reservations/{c}/confirm", code), agente)).andExpect(status().isOk());
        return code;
    }

    private void pay(String code, int amount, int expectedStatus) throws Exception {
        mvc.perform(as(post("/api/v1/reservations/{c}/payments", code), contador).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("amount", amount, "method", "TRANSFERENCIA", "reference", "TRX-1"))))
                .andExpect(status().is(expectedStatus));
    }

    @Nested
    @DisplayName("Pagos y facturación (HU-46, HU-47, HU-48)")
    class Payments {

        @Test
        @DisplayName("HU-46: la reserva muestra el pago con fecha, valor y medio")
        void recordPayment() throws Exception {
            String code = confirmed("1000000", 20, 2);
            pay(code, 500000, 201);
            mvc.perform(as(get("/api/v1/reservations/{c}/payments", code), contador))
                    .andExpect(jsonPath("$[0].amount").value(500000.0))
                    .andExpect(jsonPath("$[0].method").value("TRANSFERENCIA"))
                    .andExpect(jsonPath("$[0].paidOn").value(LocalDate.now(clock).toString()));
            mvc.perform(as(get("/api/v1/reservations/{c}/payments", code), cliente)).andExpect(status().isOk());
        }

        @Test
        @DisplayName("HU-46: no se paga una reserva pendiente ni más que el saldo")
        void paymentRules() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            String pending = request(d, 1);
            pay(pending, 100000, 422);
            String code = confirmed("1000000", 20, 1);
            mvc.perform(as(post("/api/v1/reservations/{c}/payments", code), contador).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("amount", 1000001, "method", "PSE"))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("PAGO_EXCEDE_SALDO"));
            mvc.perform(as(post("/api/v1/reservations/{c}/payments", code), cliente).contentType(MediaType.APPLICATION_JSON)
                    .content(body(Map.of("amount", 1, "method", "PSE")))).andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HU-47: la factura se emite solo con la reserva pagada y queda asociada a ella")
        void invoice() throws Exception {
            String code = confirmed("800000", 20, 2);
            mvc.perform(as(post("/api/v1/reservations/{c}/invoice", code), contador))
                    .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("SALDO_PENDIENTE"));
            pay(code, 1600000, 201);
            mvc.perform(as(post("/api/v1/reservations/{c}/invoice", code), contador))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.number").value(org.hamcrest.Matchers.startsWith("FV-")))
                    .andExpect(jsonPath("$.reservation").value(code))
                    .andExpect(jsonPath("$.totalAmount").value(1600000.0));
            mvc.perform(as(post("/api/v1/reservations/{c}/invoice", code), contador))
                    .andExpect(jsonPath("$.code").value("FACTURA_EXISTENTE"));
        }

        @Test
        @DisplayName("HU-48: el reembolso pasa de pendiente a pagado con su fecha")
        void refundPaid() throws Exception {
            String code = confirmed("1000000", 20, 1);
            mvc.perform(as(post("/api/v1/reservations/{c}/cancel", code), cliente))
                    .andExpect(jsonPath("$.refundStatus").value("PENDIENTE"));
            mvc.perform(as(post("/api/v1/reservations/{c}/refund/paid", code), contador))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.refundStatus").value("PAGADO"));
            assertThat(reservations.findByCode(code).orElseThrow().getRefundPaidAt()).isNotNull();
            mvc.perform(as(post("/api/v1/reservations/{c}/refund/paid", code), contador))
                    .andExpect(jsonPath("$.code").value("REEMBOLSO_NO_PENDIENTE"));
        }
    }

    @Nested
    @DisplayName("Gestión gerencial (HU-49, HU-50, HU-51)")
    class Management {

        @Test
        @DisplayName("HU-49: el descuento solo aplica con aprobación del Gerente y queda auditado")
        void discountNeedsApproval() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            String code = request(d, 2);
            String res = mvc.perform(as(post("/api/v1/reservations/{c}/discounts", code), asesor)
                            .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("percent", 10, "reason", "Cliente frecuente"))))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDIENTE"))
                    .andReturn().getResponse().getContentAsString();
            long id = json.readTree(res).get("id").asLong();
            assertThat(reservations.findByCode(code).orElseThrow().getTotalAmount()).isEqualByComparingTo("2000000");

            mvc.perform(as(post("/api/v1/discounts/{id}/approve", id), asesor)).andExpect(status().isForbidden());
            mvc.perform(as(post("/api/v1/discounts/{id}/approve", id), gerente))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APROBADO"));

            Reservation r = reservations.findByCode(code).orElseThrow();
            assertThat(r.getTotalAmount()).isEqualByComparingTo("1800000");
            assertThat(r.getGrossAmount()).isEqualByComparingTo("2000000");
            assertThat(auditEntries.findByReservationIdOrderByOccurredAtAscIdAsc(r.getId()))
                    .extracting(AuditEntry::getAction).contains("PROPONER_DESCUENTO", "APROBAR_DESCUENTO");
        }

        @Test
        @DisplayName("HU-49: sin motivo o por encima del 30 % no se propone")
        void discountValidation() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 20, 10);
            String code = request(d, 1);
            mvc.perform(as(post("/api/v1/reservations/{c}/discounts", code), asesor).contentType(MediaType.APPLICATION_JSON)
                    .content(body(Map.of("percent", 10, "reason", " ")))).andExpect(jsonPath("$.code").value("MOTIVO_REQUERIDO"));
            mvc.perform(as(post("/api/v1/reservations/{c}/discounts", code), asesor).contentType(MediaType.APPLICATION_JSON)
                    .content(body(Map.of("percent", 31, "reason", "x")))).andExpect(status().isUnprocessableEntity());
        }

        @Test
        @DisplayName("HU-50: la excepción exige motivo; con ella se confirma a menos de 5 días y queda auditada")
        void advanceException() throws Exception {
            Departure d = fx.departure(fx.tourPackage("1000000"), 3, 10);
            fx.hotelFor(d, 10, true);
            String code = request(d, 1);
            mvc.perform(as(post("/api/v1/reservations/{c}/confirm", code), agente))
                    .andExpect(jsonPath("$.code").value("ANTELACION_INSUFICIENTE"));
            mvc.perform(as(post("/api/v1/reservations/{c}/exception", code), gerente).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"reason\":\"\"}")).andExpect(jsonPath("$.code").value("MOTIVO_REQUERIDO"));
            mvc.perform(as(post("/api/v1/reservations/{c}/exception", code), agente).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"reason\":\"x\"}")).andExpect(status().isForbidden());
            mvc.perform(as(post("/api/v1/reservations/{c}/exception", code), gerente).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"Urgencia familiar, hotel confirmado por teléfono\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.advanceWaived").value(true));
            mvc.perform(as(post("/api/v1/reservations/{c}/confirm", code), agente))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMADA"));
            Reservation r = reservations.findByCode(code).orElseThrow();
            assertThat(auditEntries.findByReservationIdOrderByOccurredAtAscIdAsc(r.getId()))
                    .extracting(AuditEntry::getAction).contains("AUTORIZAR_EXCEPCION", "CONFIRMAR");
        }

        @Test
        @DisplayName("HU-51: el reporte se filtra por estado, destino y mes, y se exporta a CSV")
        void report() throws Exception {
            TourPackage p = fx.tourPackage("500000");
            Departure d = fx.departure(p, 25, 10);
            String code = request(d, 2);
            String month = d.getDepartureDate().toString().substring(0, 7);
            mvc.perform(as(get("/api/v1/reports/reservations"), gerente)
                            .param("status", "PENDIENTE").param("destination", p.getDestination()).param("month", month))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.count").value(1))
                    .andExpect(jsonPath("$.reservations[0].code").value(code))
                    .andExpect(jsonPath("$.byDestination[0].key").value(p.getDestination()));
            mvc.perform(as(get("/api/v1/reports/reservations.csv"), gerente).param("destination", p.getDestination()))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("reporte-reservas.csv")))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString(code)));
            mvc.perform(as(get("/api/v1/reports/reservations"), gerente).param("month", "noviembre"))
                    .andExpect(status().isUnprocessableEntity());
            mvc.perform(as(get("/api/v1/reports/reservations"), agente)).andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Administración (HU-52, HU-53)")
    class Admin {

        @Test
        @DisplayName("HU-52: crear, cambiar el rol y desactivar; el usuario desactivado ya no puede iniciar sesión")
        void users() throws Exception {
            String res = mvc.perform(as(post("/api/v1/admin/users"), admin).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("username", "nuevo.agente", "fullName", "Nuevo Agente", "email", "nuevo@agencia.co",
                                    "role", "AGENTE", "password", "clave-larga-1"))))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("AGENTE"))
                    .andReturn().getResponse().getContentAsString();
            long id = json.readTree(res).get("id").asLong();

            mvc.perform(get("/api/v1/me").with(httpBasic("nuevo.agente", "clave-larga-1")))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("AGENTE"));

            mvc.perform(as(put("/api/v1/admin/users/{id}", id), admin).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("fullName", "Nuevo Coordinador", "email", "nuevo@agencia.co", "role", "COORDINADOR"))))
                    .andExpect(jsonPath("$.role").value("COORDINADOR"));

            mvc.perform(as(post("/api/v1/admin/users/{id}/deactivate", id), admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
            mvc.perform(get("/api/v1/me").with(httpBasic("nuevo.agente", "clave-larga-1")))
                    .andExpect(status().isUnauthorized());

            mvc.perform(as(post("/api/v1/admin/users"), admin).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("username", "nuevo.agente", "fullName", "Otro", "email", "o@a.co",
                                    "role", "AGENTE", "password", "clave-larga-1"))))
                    .andExpect(jsonPath("$.code").value("USUARIO_EXISTENTE"));
            mvc.perform(as(post("/api/v1/admin/users"), gerente).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HU-53: un paquete nuevo aparece disponible para cotizar y se le programan salidas")
        void catalog() throws Exception {
            String res = mvc.perform(as(post("/api/v1/admin/packages"), admin).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("code", "PEI-01", "name", "Pereira y termales", "destination", "Pereira",
                                    "iata", "pei", "region", "Andina", "description", "Termales de Santa Rosa y Ukumarí.",
                                    "pricePerPerson", 760000, "durationDays", 3,
                                    "itinerary", "Llegada\nTermales\nRegreso"))))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.iata").value("PEI"))
                    .andReturn().getResponse().getContentAsString();
            long id = json.readTree(res).get("id").asLong();

            mvc.perform(as(get("/api/v1/packages/{id}/quote", id).param("travelers", "2"), cliente))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1520000.0));

            LocalDate date = LocalDate.now(clock).plusDays(30);
            mvc.perform(as(post("/api/v1/admin/packages/{id}/departures", id), admin).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("date", date.toString(), "time", "07:00", "meetingPoint", "El Dorado", "capacity", 15))))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.capacity").value(15));
            mvc.perform(as(get("/api/v1/packages/{id}", id), cliente))
                    .andExpect(jsonPath("$.departures[0].date").value(date.toString()));

            mvc.perform(as(post("/api/v1/admin/packages"), admin).contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("code", "PEI-01", "name", "x", "destination", "x", "iata", "PEI", "region", "x",
                                    "description", "x", "pricePerPerson", 1, "durationDays", 1, "itinerary", "x"))))
                    .andExpect(jsonPath("$.code").value("CODIGO_EXISTENTE"));
        }
    }
}
