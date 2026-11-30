package co.viajesplus.domain;

import co.viajesplus.domain.rules.AdvancePolicy;
import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** AC-005.1 y AC-005.2 · RN-04. */
class AdvancePolicyTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 18);
    private final AdvancePolicy policy = new AdvancePolicy(5);

    @Test
    @DisplayName("AC-005.1: a 4 días responde ANTELACION_INSUFICIENTE")
    void fourDaysIsNotEnough() {
        assertThatThrownBy(() -> policy.checkConfirmation(TODAY, TODAY.plusDays(4)))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> org.assertj.core.api.Assertions.assertThat(e.getCode()).isEqualTo(ErrorCode.ANTELACION_INSUFICIENTE));
    }

    @Test
    @DisplayName("AC-005.2: a 5 días sí confirma")
    void fiveDaysIsEnough() {
        assertThatCode(() -> policy.checkConfirmation(TODAY, TODAY.plusDays(5))).doesNotThrowAnyException();
    }
}
