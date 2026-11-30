package co.viajesplus.adapter.web;

import co.viajesplus.application.Formats;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** Formatos para las vistas: ${@fmt.money(x)}, ${@fmt.date(d)}… */
@Component("fmt")
public class ViewFormats {

    private static final Locale CO = Locale.of("es", "CO");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("EEE d MMM", CO);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM", CO);
    private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEEE", CO);
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", CO);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", CO);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final Clock clock;

    public ViewFormats(Clock clock) {
        this.clock = clock;
    }

    public String money(BigDecimal value) {
        return Formats.money(value);
    }

    public String date(LocalDate d) {
        return d == null ? "—" : clean(SHORT.format(d));
    }

    public String fullDate(LocalDate d) {
        return d == null ? "—" : FULL.format(d);
    }

    public String weekday(LocalDate d) {
        return d == null ? "" : WEEKDAY.format(d);
    }

    public int day(LocalDate d) {
        return d.getDayOfMonth();
    }

    public String month(LocalDate d) {
        return clean(MONTH.format(d));
    }

    public String time(LocalTime t) {
        return t == null ? "—" : TIME.format(t);
    }

    public String stamp(Instant i) {
        return i == null ? "—" : clean(STAMP.format(i.atZone(clock.getZone())));
    }

    public long daysUntil(LocalDate d) {
        return ChronoUnit.DAYS.between(LocalDate.now(clock), d);
    }

    public String relative(LocalDate d) {
        long days = daysUntil(d);
        if (days == 0) return "hoy";
        if (days == 1) return "mañana";
        if (days < 0) return "hace " + (-days) + " días";
        return "en " + days + " días";
    }

    public String percent(BigDecimal p) {
        return p == null ? "—" : p.stripTrailingZeros().toPlainString() + " %";
    }

    private static String clean(String s) {
        return s.replace(".", "");
    }
}
