package co.viajesplus.domain.rules;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** RN-04 / REQ-VIA-005: solo se confirma con N días o más de antelación (N = 5). */
public final class AdvancePolicy {

    private final int minAdvanceDays;

    public AdvancePolicy(int minAdvanceDays) {
        this.minAdvanceDays = minAdvanceDays;
    }

    public static long daysUntil(LocalDate today, LocalDate departureDate) {
        return ChronoUnit.DAYS.between(today, departureDate);
    }

    public boolean allowsConfirmation(LocalDate today, LocalDate departureDate) {
        return daysUntil(today, departureDate) >= minAdvanceDays;
    }

    public void checkConfirmation(LocalDate today, LocalDate departureDate) {
        long days = daysUntil(today, departureDate);
        if (days < minAdvanceDays) {
            throw new BusinessRuleException(ErrorCode.ANTELACION_INSUFICIENTE,
                    "La salida es en " + days + " días; para confirmar se necesitan " + minAdvanceDays + " o más.");
        }
    }

    public int minAdvanceDays() {
        return minAdvanceDays;
    }
}
