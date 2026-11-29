package com.healthdekho.ai;

/**
 * One item of the JSON list the AI must return, e.g.
 * { "productCode": "LIFE001", "reason": "...", "suitability": "HIGH" }
 * Spring AI converts the AI's JSON answer into a List of these records.
 */
public record AiSuggestion(
        String productCode,
        String reason,
        String suitability
) {
}
