package co.viajesplus.config;

import co.viajesplus.application.NotificationSender;
import co.viajesplus.adapter.notification.InAppNotificationSender;
import co.viajesplus.adapter.notification.MailNotificationSender;
import co.viajesplus.domain.rules.AdvancePolicy;
import co.viajesplus.domain.rules.QuoteCalculator;
import co.viajesplus.domain.rules.RefundPolicy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Clock;
import java.time.ZoneId;

/** Reglas del dominio como beans: los valores vienen de la configuración (spec v1.1). */
@Configuration
public class CoreConfig {

    @Bean
    Clock clock(@Value("${viajesplus.zone:America/Bogota}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }

    @Bean
    QuoteCalculator quoteCalculator(@Value("${viajesplus.rules.max-travelers:20}") int maxTravelers) {
        return new QuoteCalculator(maxTravelers);
    }

    @Bean
    AdvancePolicy advancePolicy(@Value("${viajesplus.rules.min-advance-days:5}") int minAdvanceDays) {
        return new AdvancePolicy(minAdvanceDays);
    }

    @Bean
    RefundPolicy refundPolicy() {
        return new RefundPolicy();
    }

    /**
     * ADR-004: si hay servidor SMTP configurado (spring.mail.host) el aviso sale por correo;
     * si no, se entrega en la bandeja de avisos de la aplicación.
     */
    @Bean
    NotificationSender notificationSender(ObjectProvider<JavaMailSender> mailSender,
                                          @Value("${viajesplus.notifications.from:avisos@viajesplus.co}") String from) {
        JavaMailSender mail = mailSender.getIfAvailable();
        return mail != null ? new MailNotificationSender(mail, from) : new InAppNotificationSender();
    }
}
