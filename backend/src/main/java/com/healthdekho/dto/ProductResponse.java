package com.healthdekho.dto;

import com.healthdekho.entity.InsuranceProduct;
import com.healthdekho.entity.PremiumFrequency;

import java.math.BigDecimal;

/** One insurance product (FR-1 C: Available Policies table). */
public record ProductResponse(
        Long productId,
        String productCode,
        String policyName,
        String policyType,
        Integer policyTermYears,
        BigDecimal sumInsured,
        PremiumFrequency premiumFrequency,
        BigDecimal premiumAmount,
        Integer minEntryAge,
        Integer maxEntryAge
) {
    /** Converts the JPA entity into a DTO (we never send entities to the frontend). */
    public static ProductResponse from(InsuranceProduct product) {
        return new ProductResponse(
                product.getProductId(),
                product.getProductCode(),
                product.getPolicyName(),
                product.getPolicyType(),
                product.getPolicyTermYears(),
                product.getSumInsured(),
                product.getPremiumFrequency(),
                product.getPremiumAmount(),
                product.getMinEntryAge(),
                product.getMaxEntryAge());
    }
}
