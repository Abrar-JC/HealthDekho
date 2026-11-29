package com.healthdekho.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Body of POST /api/payments.
 * amount is optional:
 *   - empty  -> every selected installment is paid in full
 *   - filled -> partial payment, allowed only when exactly ONE installment is selected
 */
public record PaymentRequest(
        @NotBlank(message = "Policy number is required")
        String policyNumber,

        @NotEmpty(message = "Select at least one installment")
        List<Long> installmentIds,

        @Positive(message = "Amount must be greater than zero")
        @Digits(integer = 13, fraction = 2, message = "Amount can have at most 2 decimal places")
        BigDecimal amount,

        @NotBlank(message = "Payment method is required")
        @Size(max = 30, message = "Payment method is too long")
        String paymentMethod
) {
}
