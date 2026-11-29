package com.healthdekho.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Returned after a policy is registered successfully. */
public record PolicyRegistrationResponse(
        String policyNumber,
        String message,
        LocalDate policyMaturityDate,
        int numberOfInstallments,
        BigDecimal totalPremiumPayable
) {
}
