package com.healthdekho.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One row of the policy search results (FR-5 B). */
public record PolicySearchResult(
        String policyNumber,
        String customerName,
        LocalDate dateOfBirth,
        String policyName,
        String policyType,
        LocalDate policyStartDate,
        LocalDate policyMaturityDate,
        BigDecimal totalPremiumPayable,
        String premiumPaymentStatus,
        BigDecimal totalPremiumPaid,
        BigDecimal remainingPremium
) {
}
