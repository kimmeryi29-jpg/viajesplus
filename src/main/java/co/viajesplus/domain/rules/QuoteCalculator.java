package co.viajesplus.domain.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * RN-01 / REQ-VIA-002: total = tarifa por persona × número de viajeros.
 * La usan igual el cliente y el asesor (HU-12), por eso vive en el dominio.
 */
public final class QuoteCalculator {

    private final int maxTravelers;

    public QuoteCalculator(int maxTravelers) {
        this.maxTravelers = maxTravelers;
    }

    public Quote quote(BigDecimal pricePerPerson, Integer travelers) {
        if (pricePerPerson == null || pricePerPerson.signum() <= 0) {
            throw BusinessRuleException.invalidField("pricePerPerson", "El paquete no tiene una tarifa válida.");
        }
        if (travelers == null || travelers < 1) {
            throw BusinessRuleException.invalidField("travelers", "Indica al menos 1 viajero.");
        }
        if (travelers > maxTravelers) {
            throw BusinessRuleException.invalidField("travelers",
                    "Una reserva admite hasta " + maxTravelers + " viajeros; para grupos más grandes haz varias.");
        }
        BigDecimal unit = pricePerPerson.setScale(2, RoundingMode.HALF_UP);
        return new Quote(unit, travelers, unit.multiply(BigDecimal.valueOf(travelers)).setScale(2, RoundingMode.HALF_UP));
    }

    public int maxTravelers() {
        return maxTravelers;
    }
}
