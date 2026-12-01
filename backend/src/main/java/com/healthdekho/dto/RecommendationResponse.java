package com.healthdekho.dto;

import com.healthdekho.entity.InsuranceProduct;
import com.healthdekho.entity.PremiumFrequency;

import java.math.BigDecimal;

/**
 * One recommended product (FR-2 D table). Product data comes from OUR database; only reason/suitability come from AI.
 * recommendationId: the saved row, sent back when the customer registers from this recommendation.
 * rank: 1 = best match (the order the AI returned, after our validation).
 */
public record RecommendationResponse(
        Long recommendationId,
        int rank,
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
    public static RecommendationResponse from(Long recommendationId, int rank, InsuranceProduct product,
                                              String reason, String suitability) {
        return new RecommendationResponse(
                recommendationId,
                rank,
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
