package com.healthdekho.controller;

import com.healthdekho.dto.RecommendationRequest;
import com.healthdekho.dto.RecommendationResult;
import com.healthdekho.service.RecommendationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** FR-2: AI recommendations. CUSTOMER role only. */
@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    // POST /api/recommendations  body: { dateOfBirth, insuranceGoals, preferredTermYears, policyType }
    @PostMapping
    public RecommendationResult recommend(@Valid @RequestBody RecommendationRequest request) {
        return recommendationService.recommend(request);
    }
}
