package co.viajesplus.domain;

import co.viajesplus.domain.rules.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T020 · CR-001 · AC-013.1 a AC-013.3 · RN-07 y RN-08. */
class RefundPolicyTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 18);
    private static final BigDecimal TOTAL = new BigDecimal("3600000.00");
    private final RefundPolicy policy = new RefundPolicy();

    @ParameterizedTest(name = "{0} días antes → {1} %")
    @DisplayName("AC-013.1/2/3: 100 % con 15+ días, 50 % de 7 a 14, 0 % con menos de 7")
    @CsvSource({"19,100", "15,100", "14,50", "10,50", "7,50", "6,0", "1,0"})
    void percentByDaysBefore(int days, int expected) {
        RefundDecision d = policy.decide(true, TOTAL, TODAY, TODAY.plusDays(days));
        assertThat(d.percent()).isEqualTo(expected);
        assertThat(d.amount()).isEqualByComparingTo(TOTAL.multiply(BigDecimal.valueOf(expected)).divide(BigDecimal.valueOf(100)));
    }

    @Test
    @DisplayName("Una reserva pendiente no tiene pagos: 0 %")
    void pendingHasNoRefund() {
        assertThat(policy.decide(false, TOTAL, TODAY, TODAY.plusDays(30)).percent()).isZero();
    }

    @Test
    @DisplayName("AC-010.2: con la fecha de salida cumplida responde SALIDA_CUMPLIDA")
    void cannotCancelOnDepartureDay() {
        assertThatThrownBy(() -> policy.decide(true, TOTAL, TODAY, TODAY))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.SALIDA_CUMPLIDA));
    }
}
