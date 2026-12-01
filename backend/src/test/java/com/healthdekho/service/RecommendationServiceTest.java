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
import com.healthdekho.entity.PremiumFrequency;
import com.healthdekho.exception.BusinessRuleException;
import com.healthdekho.repository.PolicyRecommendationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for RecommendationService (FR-2). The AI client is mocked, so Bedrock is never called.
 * Checks that only eligible products go to the AI and that invented, duplicate or incomplete
 * AI answers are dropped before anything is saved.
 */
@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    private static final String MODEL = "test-model";

    @Mock
    private ProductService productService;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private RecommendationAiClient aiClient;
    @Mock
    private PolicyRecommendationRepository recommendationRepository;

    @InjectMocks
    private RecommendationService recommendationService;

    private final LocalDate today = LocalDate.now();
    private Customer rahul;                 // 36 years old
    private InsuranceProduct health;        // entry age 18-65
    private InsuranceProduct life;          // entry age 18-60
    private InsuranceProduct familyHealth;  // entry age 18-65
    private InsuranceProduct motor;         // entry age 18-80
    private InsuranceProduct seniorPlan;    // entry age 60-80 -> not eligible for Rahul

    @BeforeEach
    void setUp() {
        rahul = TestData.customer(1L, "Rahul Sharma", today.minusYears(36), "rahul@gmail.com");
        health = TestData.product(10L, "HEALTH001", 5, PremiumFrequency.MONTHLY, "1200", 18, 65);
        life = TestData.product(20L, "LIFE001", 10, PremiumFrequency.MONTHLY, "850", 18, 60);
        familyHealth = TestData.product(30L, "HEALTH002", 5, PremiumFrequency.MONTHLY, "2000", 18, 65);
        motor = TestData.product(40L, "MOTOR001", 1, PremiumFrequency.MONTHLY, "1500", 18, 80);
        seniorPlan = TestData.product(50L, "SENIOR001", 5, PremiumFrequency.YEARLY, "9000", 60, 80);
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
    }

    private RecommendationRequest goalsOnly(String goals) {
        return new RecommendationRequest(null, goals, null, null);
    }

    /** The mocked AI answers with these suggestions; saving returns the same object. */
    private void aiAnswers(AiSuggestion... suggestions) {
        when(aiClient.getModelName()).thenReturn(MODEL);
        when(aiClient.getSuggestions(anyInt(), any(), anyList()))
                .thenReturn(new AiRecommendationResult(Arrays.asList(suggestions), "model-v1"));
        lenient().when(recommendationRepository.save(any(PolicyRecommendation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void rejectsRequestWithoutAnyInput() {
        assertThatThrownBy(() -> recommendationService.recommend(new RecommendationRequest(null, " ", null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("at least one input");
    }

    @Test
    void rejectsDateOfBirthInTheFuture() {
        RecommendationRequest request = new RecommendationRequest(today.plusDays(1), null, null, null);

        assertThatThrownBy(() -> recommendationService.recommend(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("future");
    }

    @Test
    void onlyAgeEligibleProductsAreSentToTheAi() {
        when(productService.findAvailableProducts(rahul)).thenReturn(List.of(health, seniorPlan));
        aiAnswers(new AiSuggestion("HEALTH001", "Good health cover", "HIGH"));

        recommendationService.recommend(goalsOnly("Health cover"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<InsuranceProduct>> sentToAi = ArgumentCaptor.forClass(List.class);
        verify(aiClient).getSuggestions(eq(36), any(), sentToAi.capture());
        assertThat(sentToAi.getValue()).containsExactly(health);   // senior plan filtered out by age
    }

    @Test
    void noEligibleProductsMeansTheAiIsNotCalled() {
        when(productService.findAvailableProducts(rahul)).thenReturn(List.of(seniorPlan));

        RecommendationResult result = recommendationService.recommend(goalsOnly("Retirement plan"));

        assertThat(result.recommendations()).isEmpty();
        assertThat(result.message()).contains("no eligible products");
        verify(aiClient, never()).getSuggestions(anyInt(), any(), anyList());
    }

    @Test
    void dropsInventedDuplicateIncompleteAndInvalidAiAnswers() {
        when(productService.findAvailableProducts(rahul)).thenReturn(List.of(health, life, familyHealth, motor));
        aiAnswers(
                new AiSuggestion("HEALTH001", " Covers hospital bills ", "high"),   // valid -> rank 1
                new AiSuggestion("FAKE999", "Invented product", "HIGH"),            // not in our list
                new AiSuggestion("health001", "Duplicate", "MEDIUM"),              // duplicate
                new AiSuggestion("LIFE001", "Life cover", "VERY HIGH"),            // unknown suitability
                new AiSuggestion("MOTOR001", "", "LOW"),                           // no reason
                null,                                                              // empty item
                new AiSuggestion("HEALTH002", "Family cover", "Medium"));          // valid -> rank 2

        RecommendationResult result = recommendationService.recommend(goalsOnly("Health cover for my family"));

        List<RecommendationResponse> recommendations = result.recommendations();
        assertThat(recommendations).extracting(RecommendationResponse::productCode).containsExactly("HEALTH001", "HEALTH002");
        assertThat(recommendations).extracting(RecommendationResponse::rank).containsExactly(1, 2);
        assertThat(recommendations).extracting(RecommendationResponse::suitability).containsExactly("HIGH", "MEDIUM");
        assertThat(recommendations.get(0).recommendationReason()).isEqualTo("Covers hospital bills");
        assertThat(result.aiModel()).isEqualTo(MODEL);
        assertThat(result.modelVersion()).isEqualTo("model-v1");
        assertThat(result.promptVersion()).isEqualTo(RecommendationAiClient.PROMPT_VERSION);
        verify(recommendationRepository, times(2)).save(any(PolicyRecommendation.class));
    }

    @Test
    void returnsAtMostThreeRecommendations() {
        when(productService.findAvailableProducts(rahul)).thenReturn(List.of(health, life, familyHealth, motor));
        aiAnswers(
                new AiSuggestion("HEALTH001", "Reason 1", "HIGH"),
                new AiSuggestion("HEALTH002", "Reason 2", "HIGH"),
                new AiSuggestion("LIFE001", "Reason 3", "MEDIUM"),
                new AiSuggestion("MOTOR001", "Reason 4", "LOW"));

        RecommendationResult result = recommendationService.recommend(goalsOnly("Any cover"));

        assertThat(result.recommendations()).hasSize(3);
    }

    @Test
    void savesGoalsAndPreferencesTogetherForAudit() {
        when(productService.findAvailableProducts(rahul)).thenReturn(List.of(health));
        aiAnswers(new AiSuggestion("HEALTH001", "Good cover", "HIGH"));
        RecommendationRequest request = new RecommendationRequest(today.minusYears(30), "Family cover", 5, "health");

        RecommendationResult result = recommendationService.recommend(request);

        ArgumentCaptor<PolicyRecommendation> saved = ArgumentCaptor.forClass(PolicyRecommendation.class);
        verify(recommendationRepository).save(saved.capture());
        assertThat(result.customerAge()).isEqualTo(30);   // DOB typed in the form wins over the profile
        assertThat(saved.getValue().getCustomerGoal())
                .isEqualTo("Family cover | Preferred term: 5 years | Preferred type: HEALTH");
        assertThat(saved.getValue().getCustomerAge()).isEqualTo(30);
        assertThat(saved.getValue().getAiModel()).isEqualTo(MODEL);
    }

    @Test
    void longGoalsAreCutToTheColumnSize() {
        when(productService.findAvailableProducts(rahul)).thenReturn(List.of(health));
        aiAnswers(new AiSuggestion("HEALTH001", "Good cover", "HIGH"));

        recommendationService.recommend(new RecommendationRequest(null, "x".repeat(600), null, null));

        ArgumentCaptor<PolicyRecommendation> saved = ArgumentCaptor.forClass(PolicyRecommendation.class);
        verify(recommendationRepository).save(saved.capture());
        assertThat(saved.getValue().getCustomerGoal()).hasSize(500);
    }

    @Test
    void noUsableAiAnswerGivesFriendlyMessage() {
        when(productService.findAvailableProducts(rahul)).thenReturn(List.of(health));
        aiAnswers(new AiSuggestion("FAKE999", "Invented", "HIGH"));

        RecommendationResult result = recommendationService.recommend(new RecommendationRequest(null, null, 10, null));

        assertThat(result.recommendations()).isEmpty();
        assertThat(result.message()).contains("could not find a suitable product");
        verify(recommendationRepository, never()).save(any());
    }
}
