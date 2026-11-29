package com.healthdekho.entity;

/**
 * How often a premium is paid. Stored in the database as text (e.g. "MONTHLY").
 */
public enum PremiumFrequency {
    MONTHLY,
    QUARTERLY,
    HALF_YEARLY,
    YEARLY;

    /** Number of installments in one year. Uses a Java 21 switch expression. */
    public int installmentsPerYear() {
        return switch (this) {
            case MONTHLY -> 12;
            case QUARTERLY -> 4;
            case HALF_YEARLY -> 2;
            case YEARLY -> 1;
        };
    }

    /** Number of months between two installments (12 / installmentsPerYear). */
    public int monthsBetweenInstallments() {
        return 12 / installmentsPerYear();
    }
}
