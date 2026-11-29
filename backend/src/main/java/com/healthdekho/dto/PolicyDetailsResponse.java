package com.healthdekho.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Policy summary + full installment schedule (FR-4 A and B). */
public record PolicyDetailsResponse(
        String policyNumber,
        String customerName,
        String policyName,
        Integer policyTermYears,
        LocalDate policyStartDate,
        LocalDate policyMaturityDate,
        BigDecimal totalPremiumPayable,
        BigDecimal totalPremiumPaid,
        BigDecimal totalRemainingPremium,
        String premiumPaymentStatus,   // FULLY_PAID / OVERDUE / UP_TO_DATE
        List<InstallmentResponse> installments
) {
}
