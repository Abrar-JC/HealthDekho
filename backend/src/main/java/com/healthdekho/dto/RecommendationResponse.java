package com.healthdekho.dto;

import com.healthdekho.entity.InsuranceProduct;
import com.healthdekho.entity.PremiumFrequency;

import java.math.BigDecimal;

/** One recommended product (FR-2 D table). Product data comes from OUR database; only reason/suitability come from AI. */
public record RecommendationResponse(
        Long productId,
        String productCode,
        String policyName,
        String policyType,
        Integer policyTermYears,
        BigDecimal sumInsured,
        PremiumFrequency premiumFrequency,
        BigDecimal premiumAmount,
        String recommendationReason,
        String suitability
) {
    public static RecommendationResponse from(InsuranceProduct product, String reason, String suitability) {
        return new RecommendationResponse(
                product.getProductId(),
                product.getProductCode(),
                product.getPolicyName(),
                product.getPolicyType(),
                product.getPolicyTermYears(),
                product.getSumInsured(),
                product.getPremiumFrequency(),
                product.getPremiumAmount(),
                reason,
                suitability);
    }
}
