package com.healthdekho.dto;

import com.healthdekho.entity.CustomerPolicy;
import com.healthdekho.entity.PolicyStatus;
import com.healthdekho.entity.PremiumFrequency;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One row of the customer dashboard (FR-1 B: My Policies table). */
public record PolicyResponse(
        String policyNumber,
        String policyName,
        String policyType,
        Integer policyTermYears,
        LocalDate policyStartDate,
        LocalDate policyMaturityDate,
        PremiumFrequency premiumFrequency,
        BigDecimal premiumAmount,
        BigDecimal sumInsured,
        BigDecimal totalPremiumPayable,
        PolicyStatus policyStatus
) {
    public static PolicyResponse from(CustomerPolicy policy) {
        return new PolicyResponse(
                policy.getPolicyNumber(),
                policy.getProduct().getPolicyName(),
                policy.getProduct().getPolicyType(),
                policy.getPolicyTermYears(),
                policy.getPolicyStartDate(),
                policy.getPolicyMaturityDate(),
                policy.getPremiumFrequency(),
                policy.getPremiumAmount(),
                policy.getSumInsured(),
                policy.getTotalPremiumPayable(),
                policy.getPolicyStatus());
    }
}
