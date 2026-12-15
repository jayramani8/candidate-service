package com.recruiting.candidates.common.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.convert.ConversionFailedException;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Converts every exception into an RFC 9457 {@code application/problem+json} response.
 * <p>
 * Rules: client errors explain exactly what to fix; server errors never expose internals
 * (stack traces, SQL, class names) and are logged with the request id so they can be traced.
 * Spring MVC's own exceptions (bad JSON, wrong method, unknown path, ...) are handled by the
 * {@link ResponseEntityExceptionHandler} base class and funnel through {@link #handleExceptionInternal}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final int MAX_ECHOED_VALUE_LENGTH = 60;

    /** Shared with the security layer, which rejects requests before they reach a controller. */
    public static final String REQUEST_REJECTED_DETAIL =
            "The request was rejected because a header, parameter or URL contains a forbidden value";

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> handleApiException(ApiException ex, WebRequest request) {
        return handleExceptionInternal(ex, ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage()),
                new HttpHeaders(), ex.getStatus(), request);
    }

    /** A concurrent transaction changed the row between our read and our write. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<Object> handleOptimisticLock(OptimisticLockingFailureException ex, WebRequest request) {
        return handleExceptionInternal(ex, ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                        "The candidate was modified concurrently. Reload it and apply your changes again"),
                new HttpHeaders(), HttpStatus.CONFLICT, request);
    }

    /** Last line of defence for constraints not translated by the service; never echo the SQL error. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Object> handleDataIntegrity(DataIntegrityViolationException ex, WebRequest request) {
        return handleExceptionInternal(ex, ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                        "The request conflicts with existing data"),
                new HttpHeaders(), HttpStatus.CONFLICT, request);
    }

    /**
     * The security firewall checks header values lazily, so a forbidden character (e.g. a newline) can surface
     * here when the header is first read. It is the client's fault, and the value is never echoed back.
     */
    @ExceptionHandler(RequestRejectedException.class)
    ResponseEntity<Object> handleRequestRejected(RequestRejectedException ex, WebRequest request) {
        return handleExceptionInternal(ex, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                        REQUEST_REJECTED_DETAIL),
                new HttpHeaders(), HttpStatus.BAD_REQUEST, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        return handleExceptionInternal(ex, ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                        "An unexpected error occurred. Quote the requestId when reporting this problem"),
                new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    /** Invalid JSON body fields or query parameters: list every problem so the client can fix them in one go. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
        List<Map<String, String>> errors = ex.getBindingResult().getAllErrors().stream()
                .map(GlobalExceptionHandler::toValidationError)
                .sorted(Comparator.comparing((Map<String, String> e) -> e.get("field")).thenComparing(e -> e.get("message")))
                .toList();
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, describeUnreadableBody(ex));
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    /** E.g. a path id that is not a UUID. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex,
                                                        HttpHeaders headers,
                                                        HttpStatusCode status,
                                                        WebRequest request) {
        String name = ex.getPropertyName() != null ? ex.getPropertyName() : "parameter";
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "'" + name + "' has an invalid value '" + abbreviate(ex.getValue()) + "'" + expectedTypeHint(ex.getRequiredType()));
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    /** Single funnel for every handled exception: adds the common fields and logs at the right level. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex,
                                                             Object body,
                                                             HttpHeaders headers,
                                                             HttpStatusCode status,
                                                             WebRequest request) {
        ErrorCode code = codeFor(ex, status);
        if (body == null && ex instanceof ErrorResponse errorResponse) {
            // Spring passes no body for its own exceptions (404, 405, 415, ...); build it here so it gets enriched.
            body = errorResponse.updateAndGetBody(getMessageSource(), LocaleContextHolder.getLocale());
        }
        if (body instanceof ProblemDetail problem) {
            ProblemDetails.enrich(problem, code);
        }
        if (status.is5xxServerError()) {
            log.error("Request failed: {} {}", code, request.getDescription(false), ex);
        } else {
            // Client errors are expected; the message may contain user input, so only the code is logged.
            log.info("Request rejected: status={} code={} {}", status.value(), code, request.getDescription(false));
        }
        return super.handleExceptionInternal(ex, body, headers, status, request);
    }

    private static ErrorCode codeFor(Exception ex, HttpStatusCode status) {
        return switch (ex) {
            case ApiException api -> api.getCode();
            case MethodArgumentNotValidException ignored -> ErrorCode.VALIDATION_FAILED;
            case HandlerMethodValidationException ignored -> ErrorCode.VALIDATION_FAILED;
            case HttpMessageNotReadableException ignored -> ErrorCode.MALFORMED_REQUEST;
            case TypeMismatchException ignored -> ErrorCode.INVALID_PARAMETER;
            case OptimisticLockingFailureException ignored -> ErrorCode.VERSION_CONFLICT;
            case DataIntegrityViolationException ignored -> ErrorCode.DATA_CONFLICT;
            case RequestRejectedException ignored -> ErrorCode.BAD_REQUEST;
            case NoResourceFoundException ignored -> ErrorCode.RESOURCE_NOT_FOUND;
            case HttpRequestMethodNotSupportedException ignored -> ErrorCode.METHOD_NOT_ALLOWED;
            case HttpMediaTypeNotSupportedException ignored -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
            case HttpMediaTypeNotAcceptableException ignored -> ErrorCode.NOT_ACCEPTABLE;
            default -> status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR : ErrorCode.BAD_REQUEST;
        };
    }

    /**
     * For list parameters ({@code status=NEW,UNKNOWN}) the useful type is the element type, not "List",
     * so the hint can name the allowed enum values.
     */
    private static Class<?> targetElementType(TypeMismatchException mismatch) {
        for (Throwable cause = mismatch.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConversionFailedException conversion) {
                TypeDescriptor element = conversion.getTargetType().getElementTypeDescriptor();
                return element != null ? element.getType() : conversion.getTargetType().getType();
            }
        }
        return mismatch.getRequiredType();
    }

    private static Map<String, String> toValidationError(ObjectError error) {
        String field = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
        String message = error.getDefaultMessage();
        if (error instanceof FieldError fieldError && fieldError.isBindingFailure()) {
            // Query parameter of the wrong type, e.g. minExperience=abc or status=UNKNOWN.
            TypeMismatchException mismatch = error.contains(TypeMismatchException.class)
                    ? error.unwrap(TypeMismatchException.class) : null;
            message = "has an invalid value '" + abbreviate(fieldError.getRejectedValue()) + "'"
                    + (mismatch != null ? expectedTypeHint(targetElementType(mismatch)) : "");
        }
        return Map.of("field", field, "message", message == null ? "is invalid" : message);
    }

    /** Turns Jackson's parsing errors into a precise, safe message (no class names or stack details). */
    private static String describeUnreadableBody(HttpMessageNotReadableException ex) {
        Throwable cause = ex.getMostSpecificCause();
        return switch (cause) {
            case UnrecognizedPropertyException e -> "Unknown field '" + path(e) + "'";
            case InvalidFormatException e -> "Field '" + path(e) + "' has an invalid value '" + abbreviate(e.getValue()) + "'"
                    + expectedTypeHint(e.getTargetType());
            case MismatchedInputException e -> "Field '" + path(e) + "' has the wrong type"
                    + expectedTypeHint(e.getTargetType());
            case StreamReadException ignored -> "Request body is not valid JSON";
            default -> "Request body is missing or unreadable";
        };
    }

    private static String path(JacksonException ex) {
        String path = ex.getPath().stream()
                .map(ref -> ref.getPropertyName() != null ? "." + ref.getPropertyName() : "[" + ref.getIndex() + "]")
                .collect(Collectors.joining());
        return path.startsWith(".") ? path.substring(1) : path;
    }

    /** Echoed values are cut short so a huge or hostile input cannot bloat the response. */
    private static String abbreviate(Object value) {
        String text = String.valueOf(value);
        return text.length() <= MAX_ECHOED_VALUE_LENGTH ? text : text.substring(0, MAX_ECHOED_VALUE_LENGTH) + "...";
    }

    private static String expectedTypeHint(Class<?> type) {
        if (type == null) {
            return "";
        }
        if (type.isEnum()) {
            return ". Allowed values: " + Arrays.toString(type.getEnumConstants());
        }
        return ". Expected type: " + switch (type.getSimpleName()) {
            case "Integer", "int", "Long", "long" -> "integer";
            case "UUID" -> "UUID";
            case "LocalDate" -> "date (yyyy-MM-dd)";
            case "List", "Set", "Collection" -> "array";
            case "String" -> "string";
            default -> type.getSimpleName();
        };
    }
}
