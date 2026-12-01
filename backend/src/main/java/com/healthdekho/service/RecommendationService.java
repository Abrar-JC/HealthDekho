package com.healthdekho.service;

import com.healthdekho.ai.AiRecommendationResult;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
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
 *   4. Validate the AI answer: drop invented products, duplicates and incomplete items. <- safety check
 *   5. Save the recommendations and return them (with audit information).
 */
@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    private static final int MAX_RECOMMENDATIONS = 3;
    private static final Set<String> VALID_SUITABILITY = Set.of("HIGH", "MEDIUM", "LOW");
    private static final int CUSTOMER_GOAL_MAX_LENGTH = 500;  // size of the customer_goal column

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
        String requestId = UUID.randomUUID().toString();   // groups the rows of this AI run in the logs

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
            return result(requestId, age, null, "There are no eligible products available for you right now.", List.of());
        }

        // 3. Ask the AI (throws AiServiceException -> HTTP 503 if Bedrock fails; nothing is saved)
        AiRecommendationResult aiResult = aiClient.getSuggestions(age, request, eligibleProducts);

        // 4. Validate: keep only products from OUR eligible list (map: productCode -> product)
        Map<String, InsuranceProduct> productsByCode = eligibleProducts.stream()
                .collect(Collectors.toMap(product -> product.getProductCode().toUpperCase(), Function.identity()));

        List<RecommendationResponse> recommendations = new ArrayList<>();
        Set<String> alreadyAdded = new HashSet<>();
        String customerGoal = describeCustomerInput(request);

        for (AiSuggestion suggestion : aiResult.suggestions()) {
            if (recommendations.size() == MAX_RECOMMENDATIONS) {
                break;
            }
            if (!isComplete(suggestion)) {
                continue;   // no product code or no reason -> nothing trustworthy to show
            }
            String code = suggestion.productCode().trim().toUpperCase();
            String suitability = suggestion.suitability().trim().toUpperCase();
            InsuranceProduct product = productsByCode.get(code);

            // Skip products the AI made up, unknown suitability values, and duplicates
            if (product == null || !VALID_SUITABILITY.contains(suitability) || !alreadyAdded.add(code)) {
                continue;
            }

            // 5. Save the recommendation against the customer
            int rank = recommendations.size() + 1;
            String reason = suggestion.reason().trim();
            PolicyRecommendation saved = saveRecommendation(customer, product, customerGoal, age, reason, suitability);
            recommendations.add(RecommendationResponse.from(saved.getRecommendationId(), rank, product, reason, suitability));

            log.info("AUDIT recommendation: requestId={}, recommendationId={}, customerId={}, productCode={}, rank={}, "
                            + "suitability={}, model={}, modelVersion={}, promptVersion={}",
                    requestId, saved.getRecommendationId(), customer.getCustomerId(), code, rank, suitability,
                    aiClient.getModelName(), aiResult.modelVersion(), RecommendationAiClient.PROMPT_VERSION);
        }

        String message = recommendations.isEmpty()
                ? "The AI could not find a suitable product. Try describing your goals differently."
                : "Here are your personalised recommendations.";

        return result(requestId, age, aiResult.modelVersion(), message, recommendations);
    }

    private RecommendationResult result(String requestId, int age, String modelVersion, String message,
                                        List<RecommendationResponse> recommendations) {
        return new RecommendationResult(requestId, age, aiClient.getModelName(), modelVersion,
                RecommendationAiClient.PROMPT_VERSION, LocalDateTime.now(), message, recommendations);
    }

    private boolean isComplete(AiSuggestion suggestion) {
        return suggestion != null
                && StringUtils.hasText(suggestion.productCode())
                && StringUtils.hasText(suggestion.reason())
                && StringUtils.hasText(suggestion.suitability());
    }

    /**
     * Goals AND preferences in one text for the customer_goal column (max 500 characters), e.g.
     * "Family health cover | Preferred term: 10 years | Preferred type: HEALTH"
     */
    private String describeCustomerInput(RecommendationRequest request) {
        List<String> parts = new ArrayList<>();
        if (StringUtils.hasText(request.insuranceGoals())) {
            parts.add(request.insuranceGoals().trim());
        }
        if (request.preferredTermYears() != null) {
            parts.add("Preferred term: " + request.preferredTermYears() + " years");
        }
        if (StringUtils.hasText(request.policyType())) {
            parts.add("Preferred type: " + request.policyType().trim().toUpperCase());
        }
        if (parts.isEmpty()) {
            return null;
        }
        String text = String.join(" | ", parts);
        return text.length() > CUSTOMER_GOAL_MAX_LENGTH ? text.substring(0, CUSTOMER_GOAL_MAX_LENGTH) : text;
    }

    private PolicyRecommendation saveRecommendation(Customer customer, InsuranceProduct product, String customerGoal,
                                                    int age, String reason, String suitability) {
        PolicyRecommendation recommendation = new PolicyRecommendation();
        recommendation.setCustomer(customer);
        recommendation.setProduct(product);
        recommendation.setCustomerGoal(customerGoal);
        recommendation.setCustomerAge(age);
        recommendation.setRecommendationReason(reason);
        recommendation.setSuitabilityDescription(suitability);
        recommendation.setAiModel(aiClient.getModelName());
        return recommendationRepository.save(recommendation);
    }
}
