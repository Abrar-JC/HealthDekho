package com.healthdekho.entity;

/**
 * Status of a customer policy (values allowed by the database CHECK constraint).
 */
public enum PolicyStatus {
    ACTIVE,
    LAPSED,
    MATURED
}
