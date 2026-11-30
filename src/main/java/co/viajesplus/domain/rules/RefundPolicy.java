package co.viajesplus.domain.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * CR-001 · RN-08 · REQ-VIA-013. Reembolso al cancelar una reserva CONFIRMADA:
 * <ul>
 *   <li>15 días o más antes de la salida: 100 %</li>
 *   <li>entre 7 y 14 días: 50 %</li>
 *   <li>menos de 7 días: 0 % (la reserva igual se cancela)</li>
 * </ul>
 * Una reserva PENDIENTE no tiene pagos asociados: se cancela con 0 %.
 * RN-07: no se cancela cuando la fecha de salida ya llegó.
 */
public final class RefundPolicy {

    public static final int FULL_REFUND_FROM_DAYS = 15;
    public static final int HALF_REFUND_FROM_DAYS = 7;

    public RefundDecision decide(boolean confirmed, BigDecimal total, LocalDate today, LocalDate departureDate) {
        long days = AdvancePolicy.daysUntil(today, departureDate);
        if (days <= 0) {
            throw new BusinessRuleException(ErrorCode.SALIDA_CUMPLIDA,
                    "La salida fue el " + departureDate + "; ya no se puede cancelar.");
        }
        int percent = confirmed ? percentFor(days) : 0;
        BigDecimal amount = total.multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return new RefundDecision(percent, amount, days);
    }

    public static int percentFor(long daysBefore) {
        if (daysBefore >= FULL_REFUND_FROM_DAYS) {
            return 100;
        }
        if (daysBefore >= HALF_REFUND_FROM_DAYS) {
            return 50;
        }
        return 0;
    }
}
