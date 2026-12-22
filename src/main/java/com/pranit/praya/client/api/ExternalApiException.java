package com.pranit.praya.client.api;

import com.pranit.praya.shared.exception.ApiException;
import org.springframework.http.HttpStatus;

/**
 * Raised when an outbound HTTP call performed by {@link ApiClient} fails.
 */
public class ExternalApiException extends ApiException {

    public ExternalApiException(final HttpStatus status, final String message, final Throwable cause) {
        super(status, "EXTERNAL_API_ERROR", message, cause);
    }

    public ExternalApiException(final String message, final Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, "EXTERNAL_API_ERROR", message, cause);
    }
}
