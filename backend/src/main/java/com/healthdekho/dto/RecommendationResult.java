package com.healthdekho.dto;

import java.util.List;

/** Full answer of POST /api/recommendations. */
public record RecommendationResult(
        int customerAge,
        String aiModel,
        String message,
        List<RecommendationResponse> recommendations
) {
}
