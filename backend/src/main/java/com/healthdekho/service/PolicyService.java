package com.healthdekho.service;

import com.healthdekho.dto.*;
import com.healthdekho.entity.*;
import com.healthdekho.exception.BusinessRuleException;
import com.healthdekho.exception.DuplicatePolicyException;
import com.healthdekho.exception.ResourceNotFoundException;
import com.healthdekho.repository.CustomerPolicyRepository;
import com.healthdekho.repository.PolicyRecommendationRepository;
import com.healthdekho.repository.PremiumPaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Policies:
 *   FR-1 B  - My policies (dashboard)
 *   FR-3    - Policy registration (+ preview of calculated values)
 *   FR-4 A/B - Policy details with installment schedule
 *   FR-5    - Policy search
 */
@Service
public class PolicyService {

    private static final Logger log = LoggerFactory.getLogger(PolicyService.class);

    private static final int MAX_PAGE_SIZE = 50;

    private final CustomerPolicyRepository policyRepository;
    private final PremiumPaymentRepository paymentRepository;
    private final PolicyRecommendationRepository recommendationRepository;
    private final ProductService productService;
    private final CurrentUserService currentUserService;

    public PolicyService(CustomerPolicyRepository policyRepository,
                         PremiumPaymentRepository paymentRepository,
                         PolicyRecommendationRepository recommendationRepository,
                         ProductService productService,
                         CurrentUserService currentUserService) {
        this.policyRepository = policyRepository;
        this.paymentRepository = paymentRepository;
        this.recommendationRepository = recommendationRepository;
        this.productService = productService;
        this.currentUserService = currentUserService;
    }

    // =====================================================================
    // FR-1 B: Dashboard - policies of the logged-in customer
    // =====================================================================

    @Transactional(readOnly = true)
    public List<PolicyResponse> getMyPolicies() {
        Customer customer = currentUserService.getCurrentCustomer();
        return policyRepository.findByCustomerCustomerIdOrderByPolicyStartDateDesc(customer.getCustomerId())
                .stream()
                .map(PolicyResponse::from)
                .toList();
    }

    // =====================================================================
    // FR-3: Registration
    // =====================================================================

    /** Calculates maturity date, installments and total premium for the form (nothing is saved). */
    @Transactional(readOnly = true)
    public PolicyPreviewResponse previewPolicy(Long productId, LocalDate startDate) {
        InsuranceProduct product = productService.getActiveProduct(productId);
        LocalDate start = (startDate != null) ? startDate : LocalDate.now();
        int term = product.getPolicyTermYears();

        return new PolicyPreviewResponse(
                product.getProductId(),
                product.getProductCode(),
                product.getPolicyName(),
                product.getPolicyType(),
                term,
                start,
                PremiumCalculator.calculateMaturityDate(start, term),
                product.getPremiumFrequency(),
                product.getPremiumAmount(),
                product.getSumInsured(),
                PremiumCalculator.numberOfInstallments(product.getPremiumFrequency(), term),
                PremiumCalculator.calculateTotalPremium(product.getPremiumAmount(), product.getPremiumFrequency(), term));
    }

    /**
     * Registers a new policy and its full installment schedule.
     * @Transactional: the policy and ALL installments are saved together - if anything fails, nothing is saved.
     */
    @Transactional
    public PolicyRegistrationResponse registerPolicy(PolicyRegistrationRequest request) {
        Customer customer = currentUserService.getCurrentCustomer();
        InsuranceProduct product = productService.getActiveProduct(request.productId());
        LocalDate today = LocalDate.now();
        LocalDate startDate = request.policyStartDate();

        // 1. Business validations (BusinessRuleException -> HTTP 400, DuplicatePolicyException -> HTTP 409)
        validateRegistration(customer, product, startDate, today);
        PolicyRecommendation recommendation = findSelectedRecommendation(request.recommendationId(), customer, product);

        // 2. Calculations (deterministic - no AI involved)
        int term = product.getPolicyTermYears();
        PremiumFrequency frequency = product.getPremiumFrequency();
        LocalDate maturityDate = PremiumCalculator.calculateMaturityDate(startDate, term);
        BigDecimal totalPremium = PremiumCalculator.calculateTotalPremium(product.getPremiumAmount(), frequency, term);
        int installmentCount = PremiumCalculator.numberOfInstallments(frequency, term);

        if (!maturityDate.isAfter(startDate)) {
            throw new BusinessRuleException("Policy maturity date must be after the start date.");
        }

        // 3. Build the policy (premium/term/sum are copied from the product at the time of purchase)
        CustomerPolicy policy = new CustomerPolicy();
        policy.setPolicyNumber(generatePolicyNumber());
        policy.setCustomer(customer);
        policy.setProduct(product);
        policy.setPolicyStartDate(startDate);
        policy.setPolicyMaturityDate(maturityDate);
        policy.setPolicyTermYears(term);
        policy.setPremiumFrequency(frequency);
        policy.setPremiumAmount(product.getPremiumAmount());
        policy.setSumInsured(product.getSumInsured());
        policy.setTotalPremiumPayable(totalPremium);
        policy.setPolicyStatus(PolicyStatus.ACTIVE);

        // 4. Build the installment schedule: installment 1..N
        IntStream.rangeClosed(1, installmentCount)
                .mapToObj(number -> buildInstallment(policy, number))
                .forEach(policy::addInstallment);

        // 5. Save - installments are saved too because of CascadeType.ALL.
        //    If another registration for the same customer + product wins a race, the database
        //    UNIQUE(customer_id, product_id) rule fails here -> GlobalExceptionHandler returns 409.
        policyRepository.save(policy);

        // 6. Audit: this AI recommendation was selected for registration
        if (recommendation != null) {
            log.info("AUDIT recommendation selected: recommendationId={}, customerId={}, productCode={}, policyNumber={}",
                    recommendation.getRecommendationId(), customer.getCustomerId(),
                    product.getProductCode(), policy.getPolicyNumber());
        }

        return new PolicyRegistrationResponse(
                policy.getPolicyNumber(),
                "Policy registered successfully. Your policy number is " + policy.getPolicyNumber() + ".",
                maturityDate,
                installmentCount,
                totalPremium);
    }

    private void validateRegistration(Customer customer, InsuranceProduct product, LocalDate startDate, LocalDate today) {
        if (customer.getDateOfBirth() == null || customer.getDateOfBirth().isAfter(today)) {
            throw new BusinessRuleException("Customer date of birth is missing or in the future.");
        }
        if (startDate.isBefore(today)) {
            throw new BusinessRuleException("Policy start date cannot be in the past.");
        }

        // Age eligibility (min/max entry age of the product)
        int age = PremiumCalculator.calculateAge(customer.getDateOfBirth(), today);
        if (age < product.getMinEntryAge() || age > product.getMaxEntryAge()) {
            throw new BusinessRuleException("Your age (" + age + ") is not eligible for this product. Allowed entry age: "
                    + product.getMinEntryAge() + " to " + product.getMaxEntryAge() + " years.");
        }

        // Positive amounts and term
        if (product.getPremiumAmount().signum() <= 0
                || product.getSumInsured().signum() <= 0
                || product.getPolicyTermYears() <= 0) {
            throw new BusinessRuleException("Premium amount, sum insured and policy term must be positive.");
        }

        // Duplicate rule: one policy per customer per product -> HTTP 409
        if (policyRepository.existsByCustomerCustomerIdAndProductProductId(customer.getCustomerId(), product.getProductId())) {
            throw new DuplicatePolicyException("You have already registered for " + product.getPolicyName() + ".");
        }
    }

    /**
     * When registering from an AI recommendation, the recommendation must belong to this customer
     * and be for this product. Returns null when the registration did not come from a recommendation.
     */
    private PolicyRecommendation findSelectedRecommendation(Long recommendationId, Customer customer, InsuranceProduct product) {
        if (recommendationId == null) {
            return null;
        }
        return recommendationRepository.findById(recommendationId)
                .filter(rec -> rec.getCustomer().getCustomerId().equals(customer.getCustomerId()))
                .filter(rec -> rec.getProduct().getProductId().equals(product.getProductId()))
                .orElseThrow(() -> new BusinessRuleException("This recommendation does not match the selected product."));
    }

    private PremiumInstallment buildInstallment(CustomerPolicy policy, int number) {
        LocalDate dueDate = PremiumCalculator.calculateDueDate(policy.getPolicyStartDate(), policy.getPremiumFrequency(), number);

        PremiumInstallment installment = new PremiumInstallment();
        installment.setInstallmentNumber(number);
        installment.setDueDate(dueDate);
        installment.setGracePeriodEndDate(PremiumCalculator.calculateGracePeriodEnd(dueDate));
        installment.setPremiumAmount(policy.getPremiumAmount());
        installment.setPenaltyAmount(BigDecimal.ZERO);
        installment.setAmountPaid(BigDecimal.ZERO);
        installment.setPaymentStatus(PaymentStatus.PENDING);
        return installment;
    }

    /**
     * Policy number format: HDK-<year>-<12 random hex characters>, e.g. HDK-2026-3F9A1C2B7D4E (21 characters).
     * Built from a random UUID, so two registrations at the same moment get different numbers
     * (the old "count + 1" approach could give both the same number).
     * The database UNIQUE(policy_number) rule stays as the final safety net.
     */
    private String generatePolicyNumber() {
        String policyNumber;
        do {
            String random = UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
            policyNumber = "HDK-" + Year.now().getValue() + "-" + random;
        } while (policyRepository.existsByPolicyNumber(policyNumber)); // practically never true
        return policyNumber;
    }

    // =====================================================================
    // FR-4 A/B: Policy details + premium schedule
    // =====================================================================

    @Transactional(readOnly = true)
    public PolicyDetailsResponse getPolicyDetails(String policyNumber) {
        CustomerPolicy policy = policyRepository.findByPolicyNumberIgnoreCase(policyNumber.trim())
                .orElseThrow(() -> policyNotFound(policyNumber));
        checkAccess(policy);
        return buildPolicyDetails(policy);
    }

    /**
     * A customer may only see their own policies; the admin may see all.
     * We answer "not found" (not "forbidden") so customers cannot guess other policy numbers.
     */
    public void checkAccess(CustomerPolicy policy) {
        if (currentUserService.isAdmin()) {
            return;
        }
        Customer customer = currentUserService.getCurrentCustomer();
        boolean isOwner = policy.getCustomer().getCustomerId().equals(customer.getCustomerId());
        if (!isOwner) {
            throw policyNotFound(policy.getPolicyNumber());
        }
    }

    /** Builds the summary + schedule. Also used by PaymentService after a payment. */
    public PolicyDetailsResponse buildPolicyDetails(CustomerPolicy policy) {
        LocalDate today = LocalDate.now();

        List<InstallmentResponse> installments = policy.getInstallments().stream()
                .map(installment -> InstallmentResponse.from(installment, today))
                .toList();

        BigDecimal totalPaid = paymentRepository.sumPremiumPaidByPolicyId(policy.getPolicyId());
        BigDecimal remaining = policy.getTotalPremiumPayable().subtract(totalPaid).max(BigDecimal.ZERO);

        return new PolicyDetailsResponse(
                policy.getPolicyNumber(),
                policy.getCustomer().getCustomerName(),
                policy.getProduct().getPolicyName(),
                policy.getPolicyTermYears(),
                policy.getPolicyStartDate(),
                policy.getPolicyMaturityDate(),
                policy.getTotalPremiumPayable(),
                totalPaid,
                remaining,
                calculatePaymentStatus(policy.getInstallments(), today),
                installments);
    }

    /**
     * Overall premium status of a policy:
     *   FULLY_PAID - every installment is PAID (the only way a policy counts as fully paid)
     *   OVERDUE    - at least one installment is past its grace period and unpaid
     *   UP_TO_DATE - nothing overdue, but future installments are still pending
     */
    public String calculatePaymentStatus(List<PremiumInstallment> installments, LocalDate today) {
        // Count installments per status, e.g. {PAID=2, OVERDUE=1, PENDING=57}
        Map<PaymentStatus, Long> countByStatus = installments.stream()
                .collect(Collectors.groupingBy(installment -> installment.getCurrentStatus(today), Collectors.counting()));

        long paid = countByStatus.getOrDefault(PaymentStatus.PAID, 0L);
        long overdue = countByStatus.getOrDefault(PaymentStatus.OVERDUE, 0L);

        if (!installments.isEmpty() && paid == installments.size()) {
            return "FULLY_PAID";
        }
        if (overdue > 0) {
            return "OVERDUE";
        }
        return "UP_TO_DATE";
    }

    // =====================================================================
    // FR-5: Search
    // =====================================================================

    /**
     * Allowed searches:
     *   1. policyNumber
     *   2. customerName
     *   3. policyNumber + dateOfBirth
     * Customers only get their own policies; the admin searches all policies.
     */
    @Transactional(readOnly = true)
    public PageResponse<PolicySearchResult> searchPolicies(String policyNumber, String customerName,
                                                           LocalDate dateOfBirth, int page, int size) {
        boolean hasPolicyNumber = StringUtils.hasText(policyNumber);
        boolean hasCustomerName = StringUtils.hasText(customerName);

        // --- Validate the search criteria ---
        if (!hasPolicyNumber && !hasCustomerName) {
            throw new BusinessRuleException("Enter a policy identifier or a customer name to search.");
        }
        if (hasPolicyNumber && hasCustomerName) {
            throw new BusinessRuleException("Search by policy identifier OR customer name, not both.");
        }
        if (dateOfBirth != null && !hasPolicyNumber) {
            throw new BusinessRuleException("Date of birth can only be used together with the policy identifier.");
        }
        if (hasCustomerName && customerName.trim().length() < 2) {
            throw new BusinessRuleException("Customer name must have at least 2 characters.");
        }

        // Admin: no customer row, sees everything. Customer: only their own policies.
        boolean isAdmin = currentUserService.isAdmin();
        Long customerId = isAdmin ? null : currentUserService.getCurrentCustomer().getCustomerId();
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);   // bounded result size
        int pageNumber = Math.max(page, 0);

        // --- Search 1 and 3: by policy number (single record, Optional) ---
        if (hasPolicyNumber) {
            List<PolicySearchResult> results = policyRepository.findByPolicyNumberIgnoreCase(policyNumber.trim())
                    .filter(policy -> isAdmin || policy.getCustomer().getCustomerId().equals(customerId))
                    .filter(policy -> dateOfBirth == null || policy.getCustomer().getDateOfBirth().equals(dateOfBirth))
                    .map(this::toSearchResult)
                    .stream()
                    .toList();
            return new PageResponse<>(results, 0, pageSize, results.size(), results.isEmpty() ? 0 : 1);
        }

        // --- Search 2: by customer name (many records, paginated) ---
        Pageable pageable = PageRequest.of(pageNumber, pageSize, Sort.by("policyNumber"));
        Page<CustomerPolicy> policies = isAdmin
                ? policyRepository.findByCustomerCustomerNameContainingIgnoreCase(customerName.trim(), pageable)
                : policyRepository.findByCustomerCustomerIdAndCustomerCustomerNameContainingIgnoreCase(
                        customerId, customerName.trim(), pageable);

        return PageResponse.from(policies.map(this::toSearchResult));
    }

    private PolicySearchResult toSearchResult(CustomerPolicy policy) {
        BigDecimal totalPaid = paymentRepository.sumPremiumPaidByPolicyId(policy.getPolicyId());
        BigDecimal remaining = policy.getTotalPremiumPayable().subtract(totalPaid).max(BigDecimal.ZERO);

        return new PolicySearchResult(
                policy.getPolicyNumber(),
                policy.getCustomer().getCustomerName(),
                policy.getCustomer().getDateOfBirth(),
                policy.getProduct().getPolicyName(),
                policy.getProduct().getPolicyType(),
                policy.getPolicyStartDate(),
                policy.getPolicyMaturityDate(),
                policy.getTotalPremiumPayable(),
                calculatePaymentStatus(policy.getInstallments(), LocalDate.now()),
                totalPaid,
                remaining);
    }

    private ResourceNotFoundException policyNotFound(String policyNumber) {
        return new ResourceNotFoundException("No policy found with identifier " + policyNumber);
    }
}
