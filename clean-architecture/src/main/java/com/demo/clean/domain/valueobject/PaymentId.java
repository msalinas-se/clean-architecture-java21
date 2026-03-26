package com.demo.clean.domain.valueobject;

import com.demo.clean.domain.exception.DomainException;

import java.util.Objects;
import java.util.UUID;

/** Strongly-typed Payment identifier. */
public record PaymentId(String value) {

    public PaymentId {
        Objects.requireNonNull(value, "PaymentId value cannot be null");
        if (value.isBlank()) {
            throw new DomainException("PaymentId cannot be blank");
        }
    }

    public static PaymentId generate() {
        return new PaymentId(UUID.randomUUID().toString());
    }

    public static PaymentId of(String value) {
        return new PaymentId(value);
    }

    @Override
    public String toString() { return value; }
}
