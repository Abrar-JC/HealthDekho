package com.healthdekho.dto;

import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Body of POST /api/recommendations. All fields are optional, but at least one must be filled.
 * If dateOfBirth is empty, the customer's saved date of birth is used.
 */
public record RecommendationRequest(
        @PastOrPresent(message = "Date of birth cannot be in the future")
        LocalDate dateOfBirth,

        @Size(max = 500, message = "Goals can be at most 500 characters")
        String insuranceGoals,

        @Positive(message = "Preferred term must be greater than zero")
        Integer preferredTermYears,

        String policyType
) {
}
