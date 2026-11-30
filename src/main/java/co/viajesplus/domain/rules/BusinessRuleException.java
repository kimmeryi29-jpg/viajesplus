package co.viajesplus.domain.rules;

import java.util.List;

/** Violación de una regla de negocio. La API la traduce a 422 con el código. */
public class BusinessRuleException extends RuntimeException {

    private final ErrorCode code;
    private final List<FieldViolation> violations;

    public BusinessRuleException(ErrorCode code, String message) {
        this(code, message, List.of());
    }

    public BusinessRuleException(ErrorCode code, String message, List<FieldViolation> violations) {
        super(message);
        this.code = code;
        this.violations = List.copyOf(violations);
    }

    public static BusinessRuleException invalidField(String field, String message) {
        return new BusinessRuleException(ErrorCode.DATOS_INVALIDOS, message, List.of(new FieldViolation(field, message)));
    }

    public ErrorCode getCode() {
        return code;
    }

    public List<FieldViolation> getViolations() {
        return violations;
    }

    public record FieldViolation(String field, String message) {
    }
}
