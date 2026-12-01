package com.healthdekho.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Full answer of POST /api/recommendations.
 * requestId, promptVersion, aiModel, modelVersion and generatedAt identify this AI run (audit trail).
 * modelVersion is null when Bedrock does not report it.
 */
public record RecommendationResult(
        String requestId,
        int customerAge,
        String aiModel,
        String modelVersion,
        String promptVersion,
        LocalDateTime generatedAt,
        String message,
        List<RecommendationResponse> recommendations
) {
}
