package com.demo.clean.domain.valueobject;

import com.demo.clean.domain.exception.DomainException;

import java.util.Objects;
import java.util.UUID;

/**
 * Strongly-typed Account identifier.
 * Using a wrapper type instead of raw String prevents passing the wrong ID
 * to the wrong parameter — a common source of bugs in financial systems.
 */
public record AccountId(String value) {

    public AccountId {
        Objects.requireNonNull(value, "AccountId value cannot be null");
        if (value.isBlank()) {
            throw new DomainException("AccountId cannot be blank");
        }
    }

    public static AccountId generate() {
        return new AccountId(UUID.randomUUID().toString());
    }

    public static AccountId of(String value) {
        return new AccountId(value);
    }

    @Override
    public String toString() { return value; }
}
