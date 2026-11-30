package co.viajesplus.api;

import co.viajesplus.adapter.persistence.ReservationRepository;
import co.viajesplus.adapter.persistence.TourPackageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/** T002 · ADR-002: las migraciones V1–V3 corren sobre PostgreSQL real. Se omite si no hay Docker. */
@SpringBootTest(properties = "viajesplus.demo-data=true")
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class PostgresMigrationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired TourPackageRepository packages;
    @Autowired ReservationRepository reservations;

    @Test
    @DisplayName("Flyway migra y los datos de demostración se cargan con las restricciones activas")
    void migratesAndSeeds() {
        assertThat(packages.count()).isEqualTo(7);
        assertThat(reservations.count()).isGreaterThan(5);
    }
}
