package com.demo.clean.domain.exception;

/**
 * Base exception for all domain rule violations.
 *
 * <p>Domain exceptions are meaningful business errors, not infrastructure errors.
 * They carry domain language (e.g. "Insufficient balance", "Daily limit exceeded")
 * and should be translated to HTTP status codes by the adapter layer — NOT by the domain.
 *
 * <p>In Clean Architecture this exception lives in the Entity layer (innermost circle)
 * and can be thrown by any inner layer. Outer layers catch it and map to their
 * own error representation (e.g. ProblemDetail in REST adapters).
 */
public class DomainException extends RuntimeException {

    private final String errorCode;

    public DomainException(String message) {
        super(message);
        this.errorCode = "DOMAIN_ERROR";
    }

    public DomainException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() { return errorCode; }
}
