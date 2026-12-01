package com.healthdekho.service;

import com.healthdekho.ai.AiSuggestion;
import com.healthdekho.ai.RecommendationAiClient;
import com.healthdekho.dto.RecommendationRequest;
import com.healthdekho.dto.RecommendationResponse;
import com.healthdekho.dto.RecommendationResult;
import com.healthdekho.entity.Customer;
import com.healthdekho.entity.InsuranceProduct;
import com.healthdekho.entity.PolicyRecommendation;
import com.healthdekho.exception.BusinessRuleException;
import com.healthdekho.repository.PolicyRecommendationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * FR-2: AI insurance recommendations.
 *
 * Flow:
 *   1. Work out the customer's age (Java Time API).
 *   2. Find products the customer can buy: active, not already owned, age-eligible.   <- deterministic Java
 *   3. Ask the AI to pick and explain the best ones.                                   <- AI
 *   4. Throw away anything the AI returned that is not in the list from step 2.        <- safety check
 *   5. Save the recommendations and return them.
 */
@Service
public class RecommendationService {

    private final ProductService productService;
    private final CurrentUserService currentUserService;
    private final RecommendationAiClient aiClient;
    private final PolicyRecommendationRepository recommendationRepository;

    public RecommendationService(ProductService productService,
                                 CurrentUserService currentUserService,
                                 RecommendationAiClient aiClient,
                                 PolicyRecommendationRepository recommendationRepository) {
        this.productService = productService;
        this.currentUserService = currentUserService;
        this.aiClient = aiClient;
        this.recommendationRepository = recommendationRepository;
    }

    @Transactional
    public RecommendationResult recommend(RecommendationRequest request) {
        Customer customer = currentUserService.getCurrentCustomer();
        LocalDate today = LocalDate.now();

        if (request.dateOfBirth() == null && !StringUtils.hasText(request.insuranceGoals())
                && request.preferredTermYears() == null && !StringUtils.hasText(request.policyType())) {
            throw new BusinessRuleException("Please provide at least one input (date of birth, goals, term or type).");
        }

        // 1. Age: from the DOB typed in the form, or the customer's saved DOB
        LocalDate dateOfBirth = (request.dateOfBirth() != null) ? request.dateOfBirth() : customer.getDateOfBirth();
        if (dateOfBirth.isAfter(today)) {
            throw new BusinessRuleException("Date of birth cannot be in the future.");
        }
        int age = PremiumCalculator.calculateAge(dateOfBirth, today);

        // 2. Eligible products (active + not owned + age within entry limits)
        List<InsuranceProduct> eligibleProducts = productService.findAvailableProducts(customer).stream()
                .filter(product -> age >= product.getMinEntryAge() && age <= product.getMaxEntryAge())
                .toList();

        if (eligibleProducts.isEmpty()) {
            return new RecommendationResult(age, aiClient.getModelName(),
                    "There are no eligible products available for you right now.", List.of());
        }

        // 3. Ask the AI (throws AiServiceException -> HTTP 503 if Bedrock fails; nothing is saved)
        List<AiSuggestion> suggestions = aiClient.getSuggestions(age, request, eligibleProducts);

        // 4. Keep only products that exist in OUR eligible list (map: productCode -> product)
        Map<String, InsuranceProduct> productsByCode = eligibleProducts.stream()
                .collect(Collectors.toMap(product -> product.getProductCode().toUpperCase(), Function.identity()));

        List<RecommendationResponse> recommendations = new ArrayList<>();
        Set<String> alreadyAdded = new HashSet<>();

        for (AiSuggestion suggestion : suggestions) {
            if (suggestion == null || suggestion.productCode() == null) {
                continue;
            }
            String code = suggestion.productCode().trim().toUpperCase();
            InsuranceProduct product = productsByCode.get(code);

            // Skip products the AI made up, and duplicates
            if (product == null || !alreadyAdded.add(code)) {
                continue;
            }

            String reason = StringUtils.hasText(suggestion.reason()) ? suggestion.reason().trim() : "Matches your profile.";
            String suitability = StringUtils.hasText(suggestion.suitability()) ? suggestion.suitability().trim().toUpperCase() : "MEDIUM";

            // 5. Save the recommendation against the customer
            saveRecommendation(customer, product, request.insuranceGoals(), age, reason, suitability);
            recommendations.add(RecommendationResponse.from(product, reason, suitability));
        }

        String message = recommendations.isEmpty()
                ? "The AI could not find a suitable product. Try describing your goals differently."
                : "Here are your personalised recommendations.";

        return new RecommendationResult(age, aiClient.getModelName(), message, recommendations);
    }

    private void saveRecommendation(Customer customer, InsuranceProduct product, String goals,
                                    int age, String reason, String suitability) {
        PolicyRecommendation recommendation = new PolicyRecommendation();
        recommendation.setCustomer(customer);
        recommendation.setProduct(product);
        recommendation.setCustomerGoal(StringUtils.hasText(goals) ? goals.trim() : null);
        recommendation.setCustomerAge(age);
        recommendation.setRecommendationReason(reason);
        recommendation.setSuitabilityDescription(suitability);
        recommendation.setAiModel(aiClient.getModelName());
        recommendationRepository.save(recommendation);
    }
}
