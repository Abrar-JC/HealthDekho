package com.healthdekho.service;

import com.healthdekho.dto.*;
import com.healthdekho.entity.*;
import com.healthdekho.exception.BusinessRuleException;
import com.healthdekho.exception.DuplicatePolicyException;
import com.healthdekho.exception.ResourceNotFoundException;
import com.healthdekho.repository.CustomerPolicyRepository;
import com.healthdekho.repository.PolicyRecommendationRepository;
import com.healthdekho.repository.PremiumPaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for PolicyService: FR-1 B (my policies), FR-3 (registration),
 * FR-4 A/B (policy details) and FR-5 (search). Repositories are mocked, so no database is needed.
 */
@ExtendWith(MockitoExtension.class)
class PolicyServiceTest {

    @Mock
    private CustomerPolicyRepository policyRepository;
    @Mock
    private PremiumPaymentRepository paymentRepository;
    @Mock
    private PolicyRecommendationRepository recommendationRepository;
    @Mock
    private ProductService productService;
    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private PolicyService policyService;

    private final LocalDate today = LocalDate.now();
    private Customer rahul;              // 36 years old
    private Customer priya;              // another customer
    private InsuranceProduct health;     // 5 years, monthly premium 1200, entry age 18-65
    private CustomerPolicy rahulsPolicy;

    @BeforeEach
    void setUp() {
        rahul = TestData.customer(1L, "Rahul Sharma", today.minusYears(36), "rahul@gmail.com");
        priya = TestData.customer(2L, "Priya Verma", today.minusYears(41), "priya@gmail.com");
        health = TestData.product(10L, "HEALTH001", 5, PremiumFrequency.MONTHLY, "1200", 18, 65);
        rahulsPolicy = TestData.policy(100L, "HDK-2026-1001", rahul, health, today, 60);
    }

    // ---------------- FR-1 B: my policies ----------------

    @Test
    void getMyPolicies_returnsOnlyTheLoggedInCustomersPolicies() {
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(policyRepository.findByCustomerCustomerIdOrderByPolicyStartDateDesc(1L)).thenReturn(List.of(rahulsPolicy));

        List<PolicyResponse> policies = policyService.getMyPolicies();

        assertThat(policies).hasSize(1);
        assertThat(policies.get(0).policyNumber()).isEqualTo("HDK-2026-1001");
    }

    // ---------------- FR-3: preview and registration ----------------

    @Test
    void previewPolicy_calculatesMaturityInstallmentsAndTotalPremium() {
        when(productService.getActiveProduct(10L)).thenReturn(health);

        PolicyPreviewResponse preview = policyService.previewPolicy(10L, null);   // no date -> today

        assertThat(preview.policyStartDate()).isEqualTo(today);
        assertThat(preview.policyMaturityDate()).isEqualTo(today.plusYears(5).minusDays(1));
        assertThat(preview.numberOfInstallments()).isEqualTo(60);
        assertThat(preview.totalPremiumPayable()).isEqualByComparingTo("72000");
    }

    @Test
    void registerPolicy_savesPolicyWithFullInstallmentSchedule() {
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(productService.getActiveProduct(10L)).thenReturn(health);

        PolicyRegistrationResponse response = policyService.registerPolicy(new PolicyRegistrationRequest(10L, today, null));

        ArgumentCaptor<CustomerPolicy> saved = ArgumentCaptor.forClass(CustomerPolicy.class);
        verify(policyRepository).save(saved.capture());
        CustomerPolicy policy = saved.getValue();

        assertThat(response.policyNumber()).matches("HDK-\\d{4}-[0-9A-F]{12}");
        assertThat(response.numberOfInstallments()).isEqualTo(60);
        assertThat(response.totalPremiumPayable()).isEqualByComparingTo("72000");
        assertThat(response.policyMaturityDate()).isEqualTo(today.plusYears(5).minusDays(1));

        assertThat(policy.getCustomer()).isEqualTo(rahul);
        assertThat(policy.getInstallments()).hasSize(60);
        assertThat(policy.getInstallments().get(0).getDueDate()).isEqualTo(today);
        assertThat(policy.getInstallments().get(1).getDueDate()).isEqualTo(today.plusMonths(1));
        assertThat(policy.getInstallments()).allMatch(installment -> installment.getPaymentStatus() == PaymentStatus.PENDING);
    }

    @Test
    void registerPolicy_rejectsDuplicateRegistrationWith409() {
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(productService.getActiveProduct(10L)).thenReturn(health);
        when(policyRepository.existsByCustomerCustomerIdAndProductProductId(1L, 10L)).thenReturn(true);

        assertThatThrownBy(() -> policyService.registerPolicy(new PolicyRegistrationRequest(10L, today, null)))
                .isInstanceOf(DuplicatePolicyException.class)
                .hasMessageContaining("already registered");
        verify(policyRepository, never()).save(any());
    }

    @Test
    void registerPolicy_rejectsStartDateInThePast() {
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(productService.getActiveProduct(10L)).thenReturn(health);

        assertThatThrownBy(() -> policyService.registerPolicy(new PolicyRegistrationRequest(10L, today.minusDays(1), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("cannot be in the past");
    }

    @Test
    void registerPolicy_rejectsCustomerOutsideEntryAge() {
        Customer senior = TestData.customer(3L, "Old Customer", today.minusYears(70), "old@gmail.com");
        when(currentUserService.getCurrentCustomer()).thenReturn(senior);
        when(productService.getActiveProduct(10L)).thenReturn(health);

        assertThatThrownBy(() -> policyService.registerPolicy(new PolicyRegistrationRequest(10L, today, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not eligible");
    }

    @Test
    void registerPolicy_acceptsMatchingAiRecommendation() {
        PolicyRecommendation recommendation = new PolicyRecommendation();
        recommendation.setCustomer(rahul);
        recommendation.setProduct(health);
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(productService.getActiveProduct(10L)).thenReturn(health);
        when(recommendationRepository.findById(5L)).thenReturn(Optional.of(recommendation));

        policyService.registerPolicy(new PolicyRegistrationRequest(10L, today, 5L));

        verify(policyRepository).save(any(CustomerPolicy.class));
    }

    @Test
    void registerPolicy_rejectsRecommendationForAnotherProduct() {
        InsuranceProduct life = TestData.product(20L, "LIFE001", 10, PremiumFrequency.MONTHLY, "850", 18, 60);
        PolicyRecommendation recommendation = new PolicyRecommendation();
        recommendation.setCustomer(rahul);
        recommendation.setProduct(life);
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(productService.getActiveProduct(10L)).thenReturn(health);
        when(recommendationRepository.findById(5L)).thenReturn(Optional.of(recommendation));

        assertThatThrownBy(() -> policyService.registerPolicy(new PolicyRegistrationRequest(10L, today, 5L)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("does not match");
        verify(policyRepository, never()).save(any());
    }

    // ---------------- FR-4 A/B: policy details ----------------

    @Test
    void getPolicyDetails_showsPaidAndRemainingPremiumToTheOwner() {
        when(policyRepository.findByPolicyNumberIgnoreCase("HDK-2026-1001")).thenReturn(Optional.of(rahulsPolicy));
        when(currentUserService.isAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(paymentRepository.sumPremiumPaidByPolicyId(100L)).thenReturn(new BigDecimal("2400"));

        PolicyDetailsResponse details = policyService.getPolicyDetails(" HDK-2026-1001 ");

        assertThat(details.totalPremiumPayable()).isEqualByComparingTo("72000");
        assertThat(details.totalPremiumPaid()).isEqualByComparingTo("2400");
        assertThat(details.totalRemainingPremium()).isEqualByComparingTo("69600");
        assertThat(details.installments()).hasSize(60);
        assertThat(details.premiumPaymentStatus()).isEqualTo("UP_TO_DATE");
    }

    @Test
    void getPolicyDetails_hidesAnotherCustomersPolicy() {
        when(policyRepository.findByPolicyNumberIgnoreCase("HDK-2026-1001")).thenReturn(Optional.of(rahulsPolicy));
        when(currentUserService.isAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomer()).thenReturn(priya);

        assertThatThrownBy(() -> policyService.getPolicyDetails("HDK-2026-1001"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getPolicyDetails_adminCanSeeAnyPolicy() {
        when(policyRepository.findByPolicyNumberIgnoreCase("HDK-2026-1001")).thenReturn(Optional.of(rahulsPolicy));
        when(currentUserService.isAdmin()).thenReturn(true);
        when(paymentRepository.sumPremiumPaidByPolicyId(100L)).thenReturn(BigDecimal.ZERO);

        PolicyDetailsResponse details = policyService.getPolicyDetails("HDK-2026-1001");

        assertThat(details.customerName()).isEqualTo("Rahul Sharma");
        verify(currentUserService, never()).getCurrentCustomer();
    }

    @Test
    void getPolicyDetails_unknownPolicyNumberGivesNotFound() {
        assertThatThrownBy(() -> policyService.getPolicyDetails("HDK-0000-0000"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void calculatePaymentStatus_fullyPaidOverdueAndUpToDate() {
        CustomerPolicy oldPolicy = TestData.policy(200L, "HDK-2026-2002", rahul, health, today.minusMonths(3), 3);
        List<PremiumInstallment> installments = oldPolicy.getInstallments();

        // Installment 1 is past its grace period and unpaid -> OVERDUE
        assertThat(policyService.calculatePaymentStatus(installments, today)).isEqualTo("OVERDUE");

        // Everything paid -> FULLY_PAID
        installments.forEach(TestData::markPaid);
        assertThat(policyService.calculatePaymentStatus(installments, today)).isEqualTo("FULLY_PAID");

        // Only future installments pending -> UP_TO_DATE
        assertThat(policyService.calculatePaymentStatus(rahulsPolicy.getInstallments(), today)).isEqualTo("UP_TO_DATE");
    }

    // ---------------- FR-5: search ----------------

    @Test
    void searchPolicies_validatesTheSearchCriteria() {
        assertThatThrownBy(() -> policyService.searchPolicies(null, null, null, 0, 10))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Enter a policy identifier");
        assertThatThrownBy(() -> policyService.searchPolicies("HDK-2026-1001", "Rahul", null, 0, 10))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("not both");
        assertThatThrownBy(() -> policyService.searchPolicies(null, "Rahul", today.minusYears(36), 0, 10))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("only be used together");
        assertThatThrownBy(() -> policyService.searchPolicies(null, "R", null, 0, 10))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("at least 2 characters");
    }

    @Test
    void searchPolicies_customerFindsOwnPolicyByNumberAndDateOfBirth() {
        when(currentUserService.isAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(policyRepository.findByPolicyNumberIgnoreCase("HDK-2026-1001")).thenReturn(Optional.of(rahulsPolicy));
        when(paymentRepository.sumPremiumPaidByPolicyId(100L)).thenReturn(BigDecimal.ZERO);

        PageResponse<PolicySearchResult> result =
                policyService.searchPolicies("HDK-2026-1001", null, rahul.getDateOfBirth(), 0, 10);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).remainingPremium()).isEqualByComparingTo("72000");
    }

    @Test
    void searchPolicies_wrongDateOfBirthReturnsNothing() {
        when(currentUserService.isAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(policyRepository.findByPolicyNumberIgnoreCase("HDK-2026-1001")).thenReturn(Optional.of(rahulsPolicy));

        PageResponse<PolicySearchResult> result =
                policyService.searchPolicies("HDK-2026-1001", null, today.minusYears(20), 0, 10);

        assertThat(result.content()).isEmpty();
        assertThat(result.totalPages()).isZero();
    }

    @Test
    void searchPolicies_customerCannotFindAnotherCustomersPolicy() {
        when(currentUserService.isAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomer()).thenReturn(priya);
        when(policyRepository.findByPolicyNumberIgnoreCase("HDK-2026-1001")).thenReturn(Optional.of(rahulsPolicy));

        assertThat(policyService.searchPolicies("HDK-2026-1001", null, null, 0, 10).content()).isEmpty();
    }

    @Test
    void searchPolicies_adminSearchesAllCustomersByNameWithPageSizeLimit() {
        when(currentUserService.isAdmin()).thenReturn(true);
        when(policyRepository.findByCustomerCustomerNameContainingIgnoreCase(eq("Rahul"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(rahulsPolicy), PageRequest.of(0, 50), 1));
        when(paymentRepository.sumPremiumPaidByPolicyId(100L)).thenReturn(BigDecimal.ZERO);

        PageResponse<PolicySearchResult> result = policyService.searchPolicies(null, " Rahul ", null, 0, 500);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(policyRepository).findByCustomerCustomerNameContainingIgnoreCase(eq("Rahul"), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(50);   // 500 requested, capped at 50
        assertThat(result.content()).extracting(PolicySearchResult::customerName).containsExactly("Rahul Sharma");
    }

    @Test
    void searchPolicies_customerNameSearchOnlyLooksAtOwnPolicies() {
        when(currentUserService.isAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomer()).thenReturn(rahul);
        when(policyRepository.findByCustomerCustomerIdAndCustomerCustomerNameContainingIgnoreCase(eq(1L), eq("Rahul"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        PageResponse<PolicySearchResult> result = policyService.searchPolicies(null, "Rahul", null, -1, 10);

        assertThat(result.content()).isEmpty();
        verify(policyRepository, never()).findByCustomerCustomerNameContainingIgnoreCase(any(), any());
    }
}
