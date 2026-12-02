package com.bhashavoice.service;

import com.bhashavoice.exception.ApiException;
import com.bhashavoice.exception.ErrorCode;
import org.springframework.http.HttpStatus;

/**
 * A failed Sarvam call. {@code notBilled} is true only when Sarvam definitely refused the request
 * (a 4xx response) or it was never sent; otherwise (timeouts, 5xx) we assume it may have been billed.
 */
public class SarvamException extends ApiException {
    private final boolean notBilled;

    public SarvamException(HttpStatus status, ErrorCode code, String message, boolean notBilled) {
        super(status, code, message);
        this.notBilled = notBilled;
    }

    public boolean notBilled() { return notBilled; }
}
