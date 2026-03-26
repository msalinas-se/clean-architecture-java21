package com.demo.hexagonal.domain.valueobject;

import com.demo.hexagonal.domain.exception.DomainException;
import java.util.Objects;
import java.util.UUID;

public record PaymentId(String value) {
    public PaymentId { Objects.requireNonNull(value); if (value.isBlank()) throw new DomainException("PaymentId cannot be blank"); }
    public static PaymentId generate() { return new PaymentId(UUID.randomUUID().toString()); }
    public static PaymentId of(String value) { return new PaymentId(value); }
    @Override public String toString() { return value; }
}
