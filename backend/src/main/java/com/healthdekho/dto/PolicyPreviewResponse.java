package com.healthdekho.dto;

import com.healthdekho.entity.PremiumFrequency;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Calculated values shown on the registration form BEFORE the customer submits
 * (maturity date, number of installments, total premium). All calculated by the backend.
 */
public record PolicyPreviewResponse(
        Long productId,
        String productCode,
        String policyName,
        String policyType,
        Integer policyTermYears,
        LocalDate policyStartDate,
        LocalDate policyMaturityDate,
        PremiumFrequency premiumFrequency,
        BigDecimal premiumAmount,
        BigDecimal sumInsured,
        int numberOfInstallments,
        BigDecimal totalPremiumPayable
) {
}
