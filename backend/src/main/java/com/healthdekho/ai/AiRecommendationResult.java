package com.healthdekho.ai;

import java.util.List;

/**
 * What the AI returned, plus metadata for the audit trail.
 * modelVersion is only filled when Bedrock reports it in the response - it is never guessed.
 */
public record AiRecommendationResult(
        List<AiSuggestion> suggestions,
        String modelVersion
) {
}
