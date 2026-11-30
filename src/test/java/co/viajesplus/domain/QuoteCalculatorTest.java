package co.viajesplus.domain;

import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.ErrorCode;
import co.viajesplus.domain.rules.QuoteCalculator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T006 · AC-002.1 a AC-002.3 · RN-01. */
class QuoteCalculatorTest {

    private final QuoteCalculator calculator = new QuoteCalculator(20);

    @Test
    @DisplayName("AC-002.1: $1.200.000 por persona y 3 viajeros = $3.600.000")
    void totalIsPriceTimesTravelers() {
        assertThat(calculator.quote(new BigDecimal("1200000"), 3).total()).isEqualByComparingTo("3600000");
    }

    @Test
    @DisplayName("AC-002.2: un solo viajero paga la tarifa por persona")
    void oneTraveler() {
        assertThat(calculator.quote(new BigDecimal("890000"), 1).total()).isEqualByComparingTo("890000");
    }

    @Test
    @DisplayName("AC-002.3 / AC-003.1: 0 viajeros responde DATOS_INVALIDOS en el campo travelers")
    void zeroTravelersIsInvalid() {
        assertThatThrownBy(() -> calculator.quote(new BigDecimal("1200000"), 0))
                .isInstanceOfSatisfying(BusinessRuleException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.DATOS_INVALIDOS);
                    assertThat(e.getViolations()).extracting("field").containsExactly("travelers");
                });
    }

    @Test
    void moreThanMaxTravelersIsInvalid() {
        assertThatThrownBy(() -> calculator.quote(new BigDecimal("1200000"), 21))
                .isInstanceOf(BusinessRuleException.class);
    }
}
