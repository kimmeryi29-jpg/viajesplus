package co.viajesplus.domain.rules;

import java.math.BigDecimal;

public record Quote(BigDecimal unitPrice, int travelers, BigDecimal total) {
}
