package co.viajesplus.domain.rules;

import java.math.BigDecimal;

public record RefundDecision(int percent, BigDecimal amount, long daysBefore) {
}
