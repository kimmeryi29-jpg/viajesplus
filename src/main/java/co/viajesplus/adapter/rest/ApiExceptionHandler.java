package co.viajesplus.adapter.rest;

import co.viajesplus.application.NotFoundException;
import co.viajesplus.domain.rules.BusinessRuleException;
import co.viajesplus.domain.rules.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;
import java.util.Map;

/** Contrato de errores: ProblemDetail (RFC 9457) con `code` y, si aplica, `errors` por campo. */
@RestControllerAdvice(basePackageClasses = ApiExceptionHandler.class)
public class ApiExceptionHandler {

    @ExceptionHandler(BusinessRuleException.class)
    ProblemDetail businessRule(BusinessRuleException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        p.setTitle(e.getCode().title());
        p.setProperty("code", e.getCode().name());
        if (!e.getViolations().isEmpty()) {
            p.setProperty("errors", e.getViolations().stream()
                    .map(v -> Map.of("field", v.field(), "message", v.message())).toList());
        }
        return p;
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    ProblemDetail unreadable(Exception e) {
        String field = e instanceof MethodArgumentTypeMismatchException m ? m.getName()
                : e instanceof MissingServletRequestParameterException mp ? mp.getParameterName() : "body";
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY,
                "Revisa el formato de los datos (fechas en AAAA-MM-DD, números sin puntos).");
        p.setTitle(ErrorCode.DATOS_INVALIDOS.title());
        p.setProperty("code", ErrorCode.DATOS_INVALIDOS.name());
        p.setProperty("errors", List.of(Map.of("field", field, "message", "Formato inválido.")));
        return p;
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        p.setTitle("No encontrado");
        return p;
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail forbidden(AccessDeniedException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Tu rol no permite esta operación.");
        p.setTitle("Sin permiso");
        return p;
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail unauthorized(AuthenticationException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, e.getMessage());
        p.setTitle("No autenticado");
        return p;
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    ProblemDetail conflict(ConcurrencyFailureException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Otra persona cambió este registro al mismo tiempo. Vuelve a consultarlo e intenta de nuevo.");
        p.setTitle("Conflicto de edición");
        return p;
    }
}
