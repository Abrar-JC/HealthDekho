package com.healthdekho.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Body of POST /api/payments.
 * amount is optional:
 *   - empty  -> every selected installment is paid in full
 *   - filled -> partial payment, allowed only when exactly ONE installment is selected
 * idempotencyKey (a UUID created by the browser for each payment attempt):
 *   - sending the SAME key again (double click, retry after a network error) does NOT pay twice;
 *     the first payment's receipts are returned instead.
 *   - optional, so older clients and Swagger still work (without retry protection).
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
        String paymentMethod,

        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                message = "Invalid payment request id")
        String idempotencyKey
) {
}
