package com.healthdekho.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

/**
 * Body of POST /api/policies.
 * Only the product and start date come from the user - everything else
 * (customer, premium, term, maturity, total) is taken from the database or calculated.
 * This way the user cannot send a fake premium amount.
 *
 * recommendationId is optional: filled when the customer clicked "Register" on an AI recommendation,
 * so we can record that this recommendation was selected.
 */
public record PolicyRegistrationRequest(
        @NotNull(message = "Please select a product")
        Long productId,

        @NotNull(message = "Policy start date is required")
        @FutureOrPresent(message = "Policy start date cannot be in the past")
        LocalDate policyStartDate,

        @Positive(message = "Invalid recommendation")
        Long recommendationId
) {
}
