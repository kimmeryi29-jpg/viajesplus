package co.viajesplus.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatos colombianos para textos de avisos y vistas: $3.600.000 y "lunes 23 de noviembre". */
public final class Formats {

    private static final Locale CO = Locale.of("es", "CO");
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", CO);

    private Formats() {
    }

    public static String money(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(CO);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        DecimalFormat format = new DecimalFormat("#,##0", symbols);
        return "$" + format.format(value.setScale(0, RoundingMode.HALF_UP));
    }

    public static String longDate(LocalDate date) {
        return date == null ? "—" : LONG_DATE.format(date);
    }
}
