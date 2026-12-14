package com.recruiting.candidates.common.error;

import com.recruiting.candidates.common.web.RequestIdFilter;
import org.slf4j.MDC;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

import java.time.Instant;

/**
 * Builds RFC 9457 problem responses with the extra fields every error in this API carries:
 * {@code code} (stable identifier), {@code timestamp} and {@code requestId} (matches the log line).
 */
public final class ProblemDetails {

    private ProblemDetails() {
    }

    public static ProblemDetail create(HttpStatusCode status, ErrorCode code, String detail) {
        return enrich(ProblemDetail.forStatusAndDetail(status, detail), code);
    }

    public static ProblemDetail enrich(ProblemDetail problem, ErrorCode code) {
        problem.setProperty("code", code);
        problem.setProperty("timestamp", Instant.now());
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        if (requestId != null) {
            problem.setProperty("requestId", requestId);
        }
        return problem;
    }
}
