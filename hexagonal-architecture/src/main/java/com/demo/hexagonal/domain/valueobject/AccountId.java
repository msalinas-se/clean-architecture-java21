package com.demo.hexagonal.domain.valueobject;

import com.demo.hexagonal.domain.exception.DomainException;
import java.util.Objects;
import java.util.UUID;

public record AccountId(String value) {
    public AccountId { Objects.requireNonNull(value); if (value.isBlank()) throw new DomainException("AccountId cannot be blank"); }
    public static AccountId generate() { return new AccountId(UUID.randomUUID().toString()); }
    public static AccountId of(String value) { return new AccountId(value); }
    @Override public String toString() { return value; }
}
