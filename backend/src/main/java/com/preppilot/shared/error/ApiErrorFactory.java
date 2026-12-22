package com.preppilot.shared.error;

import com.preppilot.shared.observability.CorrelationIdFilter;
import java.time.Clock;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;

@Component
public class ApiErrorFactory {
    private final Clock clock;

    public ApiErrorFactory(Clock clock) {
        this.clock = clock;
    }

    public ApiError create(HttpStatusCode status, String code, String message, String path) {
        return create(status, code, message, path, null);
    }

    public ApiError create(
            HttpStatusCode status, String code, String message, String path, List<ApiError.FieldError> fields) {
        return new ApiError(
                clock.instant(), status.value(), code, message, path, MDC.get(CorrelationIdFilter.KEY), fields);
    }
}
