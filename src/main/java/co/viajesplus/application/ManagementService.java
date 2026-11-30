package co.viajesplus.application;

import co.viajesplus.adapter.persistence.*;
import co.viajesplus.domain.model.*;
import co.viajesplus.domain.rules.AdvancePolicy;
import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Gestión gerencial: HU-49 (descuentos con aprobación), HU-50 (excepciones con motivo) y HU-51 (reporte).
 */
@Service
public class ManagementService {

    public static final BigDecimal MAX_DISCOUNT = new BigDecimal("30");

    private final ReservationRepository reservations;
    private final DiscountRequestRepository discounts;
    private final PaymentRepository payments;
    private final AppUserRepository users;
    private final AdvancePolicy advancePolicy;
    private final AuditService audit;
    private final NotificationService notifications;
    private final Clock clock;

    public ManagementService(ReservationRepository reservations, DiscountRequestRepository discounts,
                             PaymentRepository payments, AppUserRepository users, AdvancePolicy advancePolicy,
                             AuditService audit, NotificationService notifications, Clock clock) {
        this.reservations = reservations;
        this.discounts = discounts;
        this.payments = payments;
        this.users = users;
        this.advancePolicy = advancePolicy;
        this.audit = audit;
        this.notifications = notifications;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ HU-49 descuentos

    /** Reservas a las que el Asesor puede proponer descuento: activas, sin pagos y sin descuento. */
    @Transactional(readOnly = true)
    public List<Reservation> discountableReservations() {
        return reservations.findByStatusInOrderByCreatedAtDesc(List.of(ReservationStatus.PENDIENTE, ReservationStatus.CONFIRMADA))
                .stream().filter(r -> !r.getDeparture().getDepartureDate().isBefore(LocalDate.now(clock)))
                .filter(r -> !r.hasDiscount() && !payments.existsByReservationId(r.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Set<Long> reservationsWithPendingDiscount() {
        return discounts.findByStatusOrderByRequestedAtAsc(DiscountStatus.PENDIENTE).stream()
                .map(d -> d.getReservation().getId()).collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public List<DiscountRequest> pendingDiscounts() {
        return discounts.findByStatusOrderByRequestedAtAsc(DiscountStatus.PENDIENTE);
    }

    @Transactional(readOnly = true)
    public List<DiscountRequest> recentDiscounts() {
        return discounts.findTop50ByOrderByRequestedAtDesc();
    }

    @Transactional
    public DiscountRequest proposeDiscount(String code, BigDecimal percent, String reason, AppUser advisor) {
        Reservation r = find(code);
        checkDiscountable(r);
        if (percent == null || percent.signum() <= 0 || percent.compareTo(MAX_DISCOUNT) > 0) {
            throw BusinessRuleException.invalidField("percent", "El descuento debe estar entre 1 % y 30 %.");
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException(ErrorCode.MOTIVO_REQUERIDO, "Explica por qué se propone el descuento.",
                    List.of(new BusinessRuleException.FieldViolation("reason", "Escribe el motivo.")));
        }
        if (discounts.existsByReservationIdAndStatus(r.getId(), DiscountStatus.PENDIENTE)) {
            throw new BusinessRuleException(ErrorCode.DESCUENTO_INVALIDO, code + " ya tiene un descuento esperando aprobación.");
        }
        DiscountRequest request = discounts.save(new DiscountRequest(r, percent, reason.strip(), advisor, clock.instant()));
        audit.reservationChanged(r, "PROPONER_DESCUENTO", r.getStatus(), r.getStatus(), advisor,
                percent.stripTrailingZeros().toPlainString() + " % · solicitud #" + request.getId());
        for (AppUser manager : users.findByRoleAndActiveTrueOrderByFullName(Role.GERENTE)) {
            notifications.enqueue(manager, "Descuento por aprobar en " + code,
                    advisor.getFullName() + " propone " + percent.stripTrailingZeros().toPlainString() + " % sobre "
                            + Formats.money(r.getGrossAmount()) + ". Motivo: " + request.getReason());
        }
        return request;
    }

    /** El descuento solo aplica con aprobación del Gerente y queda auditado. */
    @Transactional
    public DiscountRequest decideDiscount(Long requestId, boolean approve, String note, AppUser manager) {
        DiscountRequest request = discounts.findById(requestId)
                .orElseThrow(() -> new NotFoundException("No existe la solicitud de descuento " + requestId + "."));
        if (request.getStatus() != DiscountStatus.PENDIENTE) {
            throw new BusinessRuleException(ErrorCode.DESCUENTO_INVALIDO, "Esa solicitud ya fue " + request.getStatus().label().toLowerCase() + ".");
        }
        Reservation r = reservations.findById(request.getReservation().getId()).orElseThrow();
        String cleanNote = note == null || note.isBlank() ? null : note.strip();
        if (approve) {
            checkDiscountable(r);
            BigDecimal before = r.getTotalAmount();
            r.applyDiscount(request.getPercent());
            reservations.saveAndFlush(r);
            request.decide(true, cleanNote, manager, clock.instant());
            audit.reservationChanged(r, "APROBAR_DESCUENTO", r.getStatus(), r.getStatus(), manager,
                    request.getPercent().stripTrailingZeros().toPlainString() + " % · total " + Formats.money(before)
                            + " → " + Formats.money(r.getTotalAmount()));
            notifications.enqueue(r.getCustomer(), "Descuento aplicado a " + r.getCode(),
                    "Tu reserva tiene un descuento de " + request.getPercent().stripTrailingZeros().toPlainString()
                            + " %. Nuevo total: " + Formats.money(r.getTotalAmount()) + ".");
        } else {
            request.decide(false, cleanNote, manager, clock.instant());
            audit.reservationChanged(r, "RECHAZAR_DESCUENTO", r.getStatus(), r.getStatus(), manager,
                    "solicitud #" + request.getId());
        }
        discounts.saveAndFlush(request);
        notifications.enqueue(request.getRequestedBy(), "Descuento " + (approve ? "aprobado" : "rechazado") + " en " + r.getCode(),
                (approve ? "El Gerente aprobó el " : "El Gerente rechazó el ") + request.getPercent().stripTrailingZeros().toPlainString()
                        + " %." + (cleanNote != null ? " Nota: " + cleanNote : ""));
        return request;
    }

    private void checkDiscountable(Reservation r) {
        if (!r.getStatus().holdsSeats()) {
            throw new BusinessRuleException(ErrorCode.DESCUENTO_INVALIDO,
                    "La reserva está " + r.getStatus().label().toLowerCase() + "; solo se descuentan reservas activas.");
        }
        if (r.hasDiscount()) {
            throw new BusinessRuleException(ErrorCode.DESCUENTO_INVALIDO, r.getCode() + " ya tiene un descuento aplicado.");
        }
        if (payments.existsByReservationId(r.getId())) {
            throw new BusinessRuleException(ErrorCode.DESCUENTO_INVALIDO, r.getCode() + " ya tiene pagos; el descuento debe aprobarse antes de cobrar.");
        }
    }

    // ------------------------------------------------------------------ HU-50 excepciones

    /** Pendientes que hoy no cumplen la antelación mínima y aún no tienen excepción. */
    @Transactional(readOnly = true)
    public List<Reservation> exceptionCandidates() {
        LocalDate today = LocalDate.now(clock);
        return reservations.findByStatusOrderByDeparture(ReservationStatus.PENDIENTE).stream()
                .filter(r -> !r.isAdvanceWaived())
                .filter(r -> r.getDeparture().getDepartureDate().isAfter(today))
                .filter(r -> !advancePolicy.allowsConfirmation(today, r.getDeparture().getDepartureDate()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Reservation> authorizedExceptions() {
        return reservations.findByStatusOrderByDeparture(ReservationStatus.PENDIENTE).stream()
                .filter(Reservation::isAdvanceWaived).toList();
    }

    @Transactional
    public Reservation authorizeException(String code, String reason, AppUser manager) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException(ErrorCode.MOTIVO_REQUERIDO, "La excepción exige un motivo.",
                    List.of(new BusinessRuleException.FieldViolation("reason", "Escribe el motivo de la excepción.")));
        }
        Reservation r = find(code);
        if (!r.getDeparture().getDepartureDate().isAfter(LocalDate.now(clock))) {
            throw new BusinessRuleException(ErrorCode.SALIDA_CUMPLIDA, "La salida ya llegó; no hay nada que exceptuar.");
        }
        r.waiveAdvance(reason, manager, clock.instant());
        reservations.saveAndFlush(r);
        audit.reservationChanged(r, "AUTORIZAR_EXCEPCION", r.getStatus(), r.getStatus(), manager,
                "antelación · motivo registrado en la reserva");
        for (AppUser agent : users.findByRoleAndActiveTrueOrderByFullName(Role.AGENTE)) {
            notifications.enqueue(agent, "Excepción autorizada para " + code,
                    "El Gerente autorizó confirmar " + code + " aunque la salida esté a menos de "
                            + advancePolicy.minAdvanceDays() + " días. Motivo: " + r.getAdvanceWaivedReason());
        }
        return r;
    }

    /** El agente pide la excepción; el Gerente recibe el aviso. */
    @Transactional
    public void requestException(String code, AppUser agent) {
        Reservation r = find(code);
        for (AppUser manager : users.findByRoleAndActiveTrueOrderByFullName(Role.GERENTE)) {
            notifications.enqueue(manager, "Piden excepción de antelación para " + code,
                    agent.getFullName() + " necesita confirmar " + code + " (" + r.getDeparture().getTourPackage().getName()
                            + ", salida " + r.getDeparture().getDepartureDate() + "). Revísala en Excepciones.");
        }
        audit.reservationChanged(r, "PEDIR_EXCEPCION", r.getStatus(), r.getStatus(), agent, "antelación");
    }

    // ------------------------------------------------------------------ HU-51 reporte

    public record ReportFilter(ReservationStatus status, String destination, YearMonth month) {
    }

    public record ReportRow(String key, long count, int travelers, BigDecimal amount) {
    }

    public record Report(List<Reservation> rows, List<ReportRow> byStatus, List<ReportRow> byDestination,
                         List<ReportRow> byMonth, long count, int travelers, BigDecimal amount) {
    }

    @Transactional(readOnly = true)
    public Report report(ReportFilter f) {
        List<Reservation> rows = reservations.findAllByOrderByCreatedAtDesc().stream()
                .filter(r -> f.status() == null || r.getStatus() == f.status())
                .filter(r -> f.destination() == null || f.destination().isBlank()
                        || r.getDeparture().getTourPackage().getDestination().equals(f.destination()))
                .filter(r -> f.month() == null || YearMonth.from(r.getDeparture().getDepartureDate()).equals(f.month()))
                .sorted(Comparator.comparing((Reservation r) -> r.getDeparture().getDepartureDate()))
                .toList();
        return new Report(rows,
                group(rows, r -> r.getStatus().label()),
                group(rows, r -> r.getDeparture().getTourPackage().getDestination()),
                group(rows, r -> YearMonth.from(r.getDeparture().getDepartureDate()).toString()),
                rows.size(),
                rows.stream().mapToInt(Reservation::getTravelers).sum(),
                rows.stream().map(Reservation::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Transactional(readOnly = true)
    public List<String> destinations() {
        return reservations.findAll().stream().map(r -> r.getDeparture().getTourPackage().getDestination())
                .distinct().sorted().toList();
    }

    /** Exportación CSV (separador ; para Excel en español). */
    public String toCsv(Report report) {
        StringBuilder sb = new StringBuilder("﻿reserva;estado;paquete;destino;salida;mes;viajeros;total;descuento;reembolso\n");
        for (Reservation r : report.rows()) {
            Departure d = r.getDeparture();
            sb.append(r.getCode()).append(';')
                    .append(r.getStatus().label()).append(';')
                    .append(csv(d.getTourPackage().getName())).append(';')
                    .append(csv(d.getTourPackage().getDestination())).append(';')
                    .append(d.getDepartureDate()).append(';')
                    .append(YearMonth.from(d.getDepartureDate())).append(';')
                    .append(r.getTravelers()).append(';')
                    .append(r.getTotalAmount().toPlainString()).append(';')
                    .append(r.getDiscountAmount() == null ? "0" : r.getDiscountAmount().toPlainString()).append(';')
                    .append(r.getRefundAmount() == null ? "" : r.getRefundAmount().toPlainString()).append('\n');
        }
        return sb.toString();
    }

    private static String csv(String value) {
        return value.contains(";") || value.contains("\"") ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }

    private static List<ReportRow> group(List<Reservation> rows, Function<Reservation, String> key) {
        Map<String, List<Reservation>> groups = rows.stream()
                .collect(Collectors.groupingBy(key, TreeMap::new, Collectors.toList()));
        return groups.entrySet().stream().map(e -> new ReportRow(e.getKey(), e.getValue().size(),
                e.getValue().stream().mapToInt(Reservation::getTravelers).sum(),
                e.getValue().stream().map(Reservation::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add))).toList();
    }

    private Reservation find(String code) {
        return reservations.findByCode(code).orElseThrow(() -> new NotFoundException("No existe la reserva " + code + "."));
    }
}
