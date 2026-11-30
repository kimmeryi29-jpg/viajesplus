package co.viajesplus;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ViajesPlusApplication {

    public static void main(String[] args) {
        SpringApplication.run(ViajesPlusApplication.class, args);
    }
}
