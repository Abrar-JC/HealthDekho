package com.healthdekho.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Body of POST /api/policies.
 * Only the product and start date come from the user - everything else
 * (customer, premium, term, maturity, total) is taken from the database or calculated.
 * This way the user cannot send a fake premium amount.
 */
public record PolicyRegistrationRequest(
        @NotNull(message = "Please select a product")
        Long productId,

        @NotNull(message = "Policy start date is required")
        @FutureOrPresent(message = "Policy start date cannot be in the past")
        LocalDate policyStartDate
) {
}
