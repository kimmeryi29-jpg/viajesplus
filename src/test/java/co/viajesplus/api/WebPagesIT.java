package co.viajesplus.api;

import co.viajesplus.adapter.persistence.DepartureRepository;
import co.viajesplus.adapter.persistence.ReservationRepository;
import co.viajesplus.config.DemoDataExtras;
import co.viajesplus.config.DemoDataSeeder;
import co.viajesplus.domain.model.Reservation;
import co.viajesplus.domain.model.ReservationStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;

/** Recorre cada pantalla con los datos de demostración: ninguna plantilla debe fallar al renderizar. */
@SpringBootTest(properties = "viajesplus.demo-data=true")
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class WebPagesIT {

    @Autowired MockMvc mvc;
    @Autowired ReservationRepository reservations;
    @Autowired DepartureRepository departures;
    @Autowired DemoDataExtras extras;

    @Test
    @DisplayName("Sitio público: inicio, catálogo y detalle se ven sin sesión; reservar exige ingresar")
    void publicSite() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Próximas salidas")));
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/registro")).andExpect(status().isOk());
        mvc.perform(get("/paquetes")).andExpect(status().isOk());
        var anyPackage = departures.findAll().get(0).getTourPackage().getId();
        mvc.perform(get("/paquetes/{id}", anyPackage)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ingresar para reservar")));
        mvc.perform(get("/paquetes/{id}/reservar", anyPackage).param("viajeros", "3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/mis-reservas")).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("Registro público: crea un Cliente que luego puede ingresar")
    void registerCustomer() throws Exception {
        mvc.perform(post("/registro").with(csrf()).param("nombre", "Valentina Ríos").param("correo", "vale@correo.co")
                        .param("usuario", "valentina").param("clave", "viaje-seguro").param("clave2", "viaje-seguro"))
                .andExpect(redirectedUrl("/login"));
        mvc.perform(formLogin().user("valentina").password("viaje-seguro"))
                .andExpect(authenticated().withRoles("CLIENTE"));
    }

    @Test
    @DisplayName("HU-06: con la contraseña de demostración entra y va a la pantalla de su rol")
    void formLoginRedirectsByRole() throws Exception {
        mvc.perform(formLogin().user("agente").password(DemoDataSeeder.DEMO_PASSWORD))
                .andExpect(authenticated().withRoles("AGENTE"));
        mvc.perform(get("/panel").with(user("agente").roles("AGENTE")))
                .andExpect(redirectedUrl("/agente/bandeja"));
    }

    @ParameterizedTest(name = "{0} abre {1}")
    @CsvSource({
            "cliente,CLIENTE,/paquetes",
            "cliente,CLIENTE,/mis-reservas",
            "cliente,CLIENTE,/avisos",
            "asesor,ASESOR,/paquetes",
            "agente,AGENTE,/agente/bandeja",
            "proveedor,PROVEEDOR_HOTEL,/proveedor/disponibilidad",
            "coordinador,COORDINADOR,/coordinador/salidas",
            "guia,GUIA,/ruta",
            "conductor,CONDUCTOR,/ruta",
            "contador,CONTADOR,/contador/reembolsos",
            "gerente,GERENTE,/gerente/auditoria",
            "admin,ADMIN,/admin/usuarios",
            "admin,ADMIN,/admin/catalogo",
            "admin,ADMIN,/gerente/auditoria",
            "asesor,ASESOR,/asesor/descuentos",
            "contador,CONTADOR,/contador/pagos",
            "contador,CONTADOR,/contador/facturas",
            "gerente,GERENTE,/gerente/reporte",
            "gerente,GERENTE,/gerente/descuentos",
            "gerente,GERENTE,/gerente/excepciones",
            "cliente,CLIENTE,/",
    })
    void pagesRender(String username, String role, String path) throws Exception {
        mvc.perform(get(path).with(user(username).roles(role))).andExpect(status().isOk());
    }

    @Test
    void detailPagesRender() throws Exception {
        var anyPackage = departures.findAll().get(0).getTourPackage().getId();
        mvc.perform(get("/paquetes/{id}", anyPackage).with(user("cliente").roles("CLIENTE"))).andExpect(status().isOk());
        mvc.perform(get("/paquetes/{id}", anyPackage).param("viajeros", "0").with(user("asesor").roles("ASESOR")))
                .andExpect(status().isOk());

        var mine = reservations.findAll().stream()
                .filter(r -> r.getCustomer().getUsername().equals("cliente") && r.getStatus() == ReservationStatus.CONFIRMADA)
                .findFirst().orElseThrow();
        mvc.perform(get("/reservas/{c}", mine.getCode()).with(user("cliente").roles("CLIENTE"))).andExpect(status().isOk());
        mvc.perform(get("/reservas/{c}/cancelar", mine.getCode()).with(user("cliente").roles("CLIENTE"))).andExpect(status().isOk());
        mvc.perform(get("/reservas/{c}", mine.getCode()).with(user("gerente").roles("GERENTE"))).andExpect(status().isOk());
        mvc.perform(get("/reservas/{c}", mine.getCode()).with(user("cliente2").roles("CLIENTE"))).andExpect(status().isForbidden());

        mvc.perform(get("/contador/reservas/{c}", mine.getCode()).with(user("contador").roles("CONTADOR"))).andExpect(status().isOk());
        mvc.perform(get("/gerente/reporte").param("estado", "CONFIRMADA").param("mes", "")
                .with(user("gerente").roles("GERENTE"))).andExpect(status().isOk());
        mvc.perform(get("/gerente/reporte.csv").with(user("gerente").roles("GERENTE")))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString(mine.getCode())));
        var anyPackage2 = mine.getDeparture().getTourPackage().getId();
        mvc.perform(get("/admin/catalogo/{id}", anyPackage2).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        var adminUser = mine.getCustomer().getId();
        mvc.perform(get("/admin/usuarios/{id}", adminUser).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());

        Long departureId = mine.getDeparture().getId();
        mvc.perform(get("/coordinador/salidas/{id}", departureId).with(user("coordinador").roles("COORDINADOR"))).andExpect(status().isOk());
        mvc.perform(get("/ruta/{id}", departureId).with(user("guia").roles("GUIA"))).andExpect(status().isOk());
        mvc.perform(get("/ruta/{id}", departureId).with(user("guia2").roles("GUIA"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("HU-47: la factura la ve el cliente dueño y no otro cliente")
    void invoicePage() throws Exception {
        var invoiced = reservations.findAll().stream()
                .filter(r -> r.getCustomer().getUsername().equals("cliente") && r.getStatus() == ReservationStatus.CONFIRMADA)
                .findFirst().orElseThrow();
        mvc.perform(get("/facturas/FV-00001").with(user("cliente").roles("CLIENTE"))).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(invoiced.getCode())));
        mvc.perform(get("/facturas/FV-00001").with(user("cliente2").roles("CLIENTE"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Un rol sin permiso ve la página 403")
    void forbiddenPage() throws Exception {
        mvc.perform(get("/agente/bandeja").with(user("cliente").roles("CLIENTE"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Datos extra para la exposición: se crean sin errores y cubren cada estado, reembolsos, pagos y descuentos")
    void demoExtras() throws Exception {
        assertThat(extras.failures()).isEmpty();
        var all = reservations.findAll();
        assertThat(all).filteredOn(r -> r.getStatus() == ReservationStatus.PENDIENTE).hasSizeGreaterThanOrEqualTo(10);
        assertThat(all).filteredOn(r -> r.getStatus() == ReservationStatus.RECHAZADA).hasSizeGreaterThanOrEqualTo(3);
        assertThat(all).filteredOn(r -> r.getStatus() == ReservationStatus.CANCELADA)
                .extracting(r -> r.getRefundPercent().intValue())
                .contains(100, 50, 0);
        assertThat(all).filteredOn(r -> r.getCustomer().getUsername().equals("cliente")
                && r.getStatus() == ReservationStatus.CONFIRMADA).hasSizeGreaterThanOrEqualTo(4);

        mvc.perform(formLogin().user("cliente6").password(DemoDataSeeder.DEMO_PASSWORD))
                .andExpect(authenticated().withRoles("CLIENTE"));
        for (String[] page : new String[][]{{"cliente3", "CLIENTE", "/mis-reservas"}, {"guia3", "GUIA", "/ruta"},
                {"conductor3", "CONDUCTOR", "/ruta"}, {"contador", "CONTADOR", "/contador/reembolsos"},
                {"contador", "CONTADOR", "/contador/pagos"}, {"contador", "CONTADOR", "/contador/facturas"},
                {"asesor", "ASESOR", "/asesor/descuentos"}, {"gerente", "GERENTE", "/gerente/descuentos"},
                {"gerente", "GERENTE", "/gerente/excepciones"}, {"gerente", "GERENTE", "/gerente/reporte"},
                {"agente", "AGENTE", "/agente/bandeja"}, {"gerente", "GERENTE", "/gerente/auditoria"}}) {
            mvc.perform(get(page[2]).with(user(page[0]).roles(page[1]))).andExpect(status().isOk());
        }
        Reservation zeroPercent = all.stream()
                .filter(r -> r.getCustomer().getUsername().equals("cliente") && r.getStatus() == ReservationStatus.CONFIRMADA)
                .filter(r -> r.getDeparture().getDepartureDate().isBefore(java.time.LocalDate.now().plusDays(7)))
                .findFirst().orElseThrow();
        mvc.perform(get("/reservas/{c}/cancelar", zeroPercent.getCode()).with(user("cliente").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Esta cancelación no tiene reembolso")));
    }

    @Test
    @DisplayName("Rechazar sin motivo desde la web vuelve a la bandeja con el error")
    void rejectWithoutReasonShowsError() throws Exception {
        var pending = reservations.findByStatusOrderByDeparture(ReservationStatus.PENDIENTE).get(0);
        mvc.perform(post("/agente/reservas/{c}/rechazar", pending.getCode()).param("motivo", "")
                        .with(user("agente").roles("AGENTE")).with(csrf()))
                .andExpect(redirectedUrl("/agente/bandeja"))
                .andExpect(flash().attribute("errorCode", "MOTIVO_REQUERIDO"));
    }
}
