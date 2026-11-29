package com.healthdekho.ai;

import com.healthdekho.dto.RecommendationRequest;
import com.healthdekho.entity.InsuranceProduct;
import com.healthdekho.exception.AiServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * AI integration layer: the ONLY class that talks to the AI model (Amazon Bedrock via Spring AI).
 *
 * We send the AI:
 *   - the customer's age and inputs
 *   - the list of products the customer is ALLOWED to buy (from our database)
 * and ask for a JSON list of { productCode, reason, suitability }.
 *
 * The AI only ranks and explains. It does NOT decide eligibility, prices or anything financial.
 */
@Component
public class RecommendationAiClient {

    private static final Logger log = LoggerFactory.getLogger(RecommendationAiClient.class);

    private static final String SYSTEM_PROMPT = """
            You are an insurance advisor for HealthDekho.
            Recommend products ONLY from the product list given to you. Never invent products.
            Use the exact productCode from the list.
            Recommend at most 3 products, best match first.
            For each product give a short reason (1-2 sentences) linked to the customer's goals,
            and a suitability of HIGH, MEDIUM or LOW.
            Do not mention prices other than those in the list.
            """;

    private final ChatClient chatClient;
    private final String modelName;

    // ChatClient.Builder is created automatically by Spring AI from application.yml (Bedrock settings)
    public RecommendationAiClient(ChatClient.Builder chatClientBuilder,
                                  @Value("${spring.ai.bedrock.converse.chat.options.model}") String modelName) {
        this.chatClient = chatClientBuilder.build();
        this.modelName = modelName;
    }

    public String getModelName() {
        return modelName;
    }

    public List<AiSuggestion> getSuggestions(int age, RecommendationRequest request, List<InsuranceProduct> products) {
        String userPrompt = buildUserPrompt(age, request, products);

        try {
            // .entity(...) asks Spring AI to add JSON format instructions to the prompt
            // and convert the AI's JSON answer into List<AiSuggestion>
            List<AiSuggestion> suggestions = chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(userPrompt)
                    .call()
                    .entity(new ParameterizedTypeReference<List<AiSuggestion>>() {
                    });
            return (suggestions != null) ? suggestions : List.of();
        } catch (Exception e) {
            log.error("Bedrock call failed: {}", e.getMessage());
            throw new AiServiceException("AI recommendations are temporarily unavailable. Please try again later.", e);
        }
    }

    private String buildUserPrompt(int age, RecommendationRequest request, List<InsuranceProduct> products) {
        String productList = products.stream()
                .map(p -> "- productCode=%s | name=%s | type=%s | term=%d years | premium=%s %s | sumInsured=%s"
                        .formatted(p.getProductCode(), p.getPolicyName(), p.getPolicyType(), p.getPolicyTermYears(),
                                p.getPremiumAmount(), p.getPremiumFrequency(), p.getSumInsured()))
                .collect(Collectors.joining("\n"));

        return """
                Customer details:
                - Age: %d
                - Insurance goals and preferences: %s
                - Preferred policy term: %s
                - Preferred insurance type: %s

                Products the customer can buy:
                %s
                """.formatted(
                age,
                valueOrDash(request.insuranceGoals()),
                request.preferredTermYears() == null ? "-" : request.preferredTermYears() + " years",
                valueOrDash(request.policyType()),
                productList);
    }

    private String valueOrDash(String value) {
        return (value == null || value.isBlank()) ? "-" : value.trim();
    }
}
