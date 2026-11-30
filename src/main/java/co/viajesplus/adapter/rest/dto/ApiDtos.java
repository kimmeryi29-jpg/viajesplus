package co.viajesplus.adapter.rest.dto;

import co.viajesplus.domain.model.*;
import co.viajesplus.domain.rules.Quote;
import co.viajesplus.domain.rules.RefundDecision;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Cuerpos de petición y respuesta del contrato openapi (ver /swagger-ui.html). */
public final class ApiDtos {

    private ApiDtos() {
    }

    // ---- Peticiones
    public record ReservationRequest(Long packageId, LocalDate departureDate, Integer travelers) {
    }

    public record RejectRequest(String reason) {
    }

    public record HotelAssignmentRequest(Long hotelId) {
    }

    public record CrewRequest(Long guideId, Long driverId) {
    }

    public record CapacityRequest(Integer capacity) {
    }

    public record AvailabilityRequest(Long hotelId, Long departureId, Integer guestCapacity, BigDecimal ratePerNight,
                                      Boolean confirmed) {
    }

    public record IncidentRequest(String message) {
    }

    public record PaymentRequest(BigDecimal amount, String method, String reference, LocalDate paidOn) {
    }

    public record DiscountRequestBody(BigDecimal percent, String reason) {
    }

    public record NoteRequest(String note) {
    }

    public record ReasonRequest(String reason) {
    }

    public record UserRequest(String username, String fullName, String email, String role, String password) {
    }

    public record PackageRequest(String code, String name, String destination, String iata, String region,
                                 String description, BigDecimal pricePerPerson, Integer durationDays, String itinerary) {
    }

    public record DepartureRequest(LocalDate date, LocalTime time, String meetingPoint, Integer capacity) {
    }

    public record PaymentResponse(Long id, String reservation, BigDecimal amount, String method, String reference,
                                  LocalDate paidOn, String recordedBy) {
        public static PaymentResponse of(Payment p) {
            return new PaymentResponse(p.getId(), p.getReservation().getCode(), p.getAmount(), p.getMethod().name(),
                    p.getReference(), p.getPaidOn(), p.getRecordedBy().getUsername());
        }
    }

    public record InvoiceResponse(String number, String reservation, String customerName, String description,
                                  BigDecimal grossAmount, BigDecimal discountAmount, BigDecimal totalAmount, Instant issuedAt) {
        public static InvoiceResponse of(Invoice i) {
            return new InvoiceResponse(i.getNumber(), i.getReservation().getCode(), i.getCustomerName(), i.getDescription(),
                    i.getGrossAmount(), i.getDiscountAmount(), i.getTotalAmount(), i.getIssuedAt());
        }
    }

    public record DiscountResponse(Long id, String reservation, BigDecimal percent, String reason, String status,
                                   String requestedBy, String decidedBy) {
        public static DiscountResponse of(DiscountRequest d) {
            return new DiscountResponse(d.getId(), d.getReservation().getCode(), d.getPercent(), d.getReason(),
                    d.getStatus().name(), d.getRequestedBy().getUsername(),
                    d.getDecidedBy() == null ? null : d.getDecidedBy().getUsername());
        }
    }

    public record UserResponse(Long id, String username, String fullName, String email, String role, boolean active) {
        public static UserResponse of(AppUser u) {
            return new UserResponse(u.getId(), u.getUsername(), u.getFullName(), u.getEmail(), u.getRole().name(), u.isActive());
        }
    }

    public record ReportResponse(long count, int travelers, BigDecimal amount,
                                 List<co.viajesplus.application.ManagementService.ReportRow> byStatus,
                                 List<co.viajesplus.application.ManagementService.ReportRow> byDestination,
                                 List<co.viajesplus.application.ManagementService.ReportRow> byMonth,
                                 List<ReservationResponse> reservations) {
    }

    // ---- Respuestas
    public record MeResponse(String username, String fullName, String role, String roleLabel) {
        public static MeResponse of(AppUser u) {
            return new MeResponse(u.getUsername(), u.getFullName(), u.getRole().name(), u.getRole().label());
        }
    }

    public record DepartureResponse(Long id, LocalDate date, LocalTime time, String meetingPoint, int capacity,
                                    int seatsAvailable, int seatsConfirmed, String guide, String driver) {
        public static DepartureResponse of(Departure d) {
            return new DepartureResponse(d.getId(), d.getDepartureDate(), d.getDepartureTime(), d.getMeetingPoint(),
                    d.getCapacity(), d.getSeatsAvailable(), d.getSeatsConfirmed(),
                    d.getGuide() == null ? null : d.getGuide().getUsername(),
                    d.getDriver() == null ? null : d.getDriver().getUsername());
        }
    }

    public record PackageResponse(Long id, String code, String name, String destination, String iata, String region,
                                  String description, BigDecimal pricePerPerson, int durationDays,
                                  List<String> itinerary, List<DepartureResponse> departures) {
        public static PackageResponse of(TourPackage p, List<Departure> departures) {
            return new PackageResponse(p.getId(), p.getCode(), p.getName(), p.getDestination(), p.getIata(),
                    p.getRegion(), p.getDescription(), p.getPricePerPerson(), p.getDurationDays(),
                    p.getItineraryDays(), departures.stream().map(DepartureResponse::of).toList());
        }
    }

    public record QuoteResponse(Long packageId, BigDecimal pricePerPerson, int travelers, BigDecimal total) {
        public static QuoteResponse of(Long packageId, Quote q) {
            return new QuoteResponse(packageId, q.unitPrice(), q.travelers(), q.total());
        }
    }

    public record ReservationResponse(String code, String status, String customer, String packageCode,
                                      String packageName, LocalDate departureDate, LocalTime departureTime,
                                      String meetingPoint, int travelers, BigDecimal unitPrice, BigDecimal totalAmount,
                                      String rejectionReason, String hotel, Instant createdAt, Instant decidedAt,
                                      BigDecimal refundPercent, BigDecimal refundAmount, Instant cancelledAt,
                                      BigDecimal grossAmount, BigDecimal discountPercent, BigDecimal discountAmount,
                                      String refundStatus, boolean advanceWaived) {
        public static ReservationResponse of(Reservation r) {
            Departure d = r.getDeparture();
            return new ReservationResponse(r.getCode(), r.getStatus().name(), r.getCustomer().getUsername(),
                    d.getTourPackage().getCode(), d.getTourPackage().getName(), d.getDepartureDate(),
                    d.getDepartureTime(), d.getMeetingPoint(), r.getTravelers(), r.getUnitPrice(), r.getTotalAmount(),
                    r.getRejectionReason(), r.getHotel() == null ? null : r.getHotel().getName(), r.getCreatedAt(),
                    r.getDecidedAt(), r.getRefundPercent(), r.getRefundAmount(), r.getCancelledAt(),
                    r.getGrossAmount(), r.getDiscountPercent(), r.getDiscountAmount(),
                    r.getRefundStatus() == null ? null : r.getRefundStatus().name(), r.isAdvanceWaived());
        }
    }

    public record RefundPreviewResponse(String code, int refundPercent, BigDecimal refundAmount, long daysBeforeDeparture) {
        public static RefundPreviewResponse of(String code, RefundDecision d) {
            return new RefundPreviewResponse(code, d.percent(), d.amount(), d.daysBefore());
        }
    }

    public record AuditResponse(Long id, Long reservationId, String entityType, Long entityId, String action,
                                String fromStatus, String toStatus, String actor, String actorRole, Instant at,
                                String detail) {
        public static AuditResponse of(AuditEntry a) {
            return new AuditResponse(a.getId(), a.getReservationId(), a.getEntityType(), a.getEntityId(), a.getAction(),
                    a.getFromStatus(), a.getToStatus(), a.getActorUsername(), a.getActorRole(), a.getOccurredAt(),
                    a.getDetail());
        }
    }

    public record HotelOptionResponse(Long hotelId, String hotel, int guestCapacity, int guestsFree,
                                      BigDecimal ratePerNight, boolean confirmed) {
        public static HotelOptionResponse of(HotelAvailability a) {
            return new HotelOptionResponse(a.getHotel().getId(), a.getHotel().getName(), a.getGuestCapacity(),
                    a.getGuestsFree(), a.getRatePerNight(), a.isConfirmed());
        }
    }

    public record ItineraryResponse(DepartureResponse departure, String packageName, List<String> days,
                                    int travelers, List<GroupMember> group, List<IncidentResponse> incidents) {
    }

    public record GroupMember(String reservation, String customerName, int travelers, String hotel) {
    }

    public record IncidentResponse(Long id, String author, String message, Instant at) {
        public static IncidentResponse of(TourIncident i) {
            return new IncidentResponse(i.getId(), i.getAuthor().getUsername(), i.getMessage(), i.getCreatedAt());
        }
    }
}
