package com.demo.clean.domain.valueobject;

/**
 * Supported payment currencies. Using an enum rather than a raw String
 * makes invalid currencies a compile-time error instead of a runtime one.
 */
public enum Currency {
    USD, EUR, GBP, JPY, CAD
}
