package com.healthdekho.service;

import com.healthdekho.dto.PaymentHistoryResponse;
import com.healthdekho.dto.PaymentReceipt;
import com.healthdekho.dto.PaymentRequest;
import com.healthdekho.dto.PaymentResponse;
import com.healthdekho.entity.CustomerPolicy;
import com.healthdekho.entity.PaymentStatus;
import com.healthdekho.entity.PremiumInstallment;
import com.healthdekho.entity.PremiumPayment;
import com.healthdekho.exception.BusinessRuleException;
import com.healthdekho.exception.ResourceNotFoundException;
import com.healthdekho.repository.CustomerPolicyRepository;
import com.healthdekho.repository.PremiumPaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * FR-4 C: Premium payment processing (simulated - no real payment gateway).
 *
 * Rules:
 *  1. Only unpaid installments of this policy can be paid (no duplicate payments).
 *  2. Installments must be paid oldest first.
 *  3. Several installments selected -> each is paid in full.
 *     One installment selected      -> a smaller (partial) amount is allowed.
 *  4. Amount can never be more than what is outstanding (no overpayment).
 *  5. Paid after the grace period -> 10% penalty of the OUTSTANDING premium, charged once.
 *  6. Penalty is collected first, then the premium.
 *  7. The same payment request (same idempotencyKey) is processed only once.
 */
@Service
public class PaymentService {

    private final CustomerPolicyRepository policyRepository;
    private final PremiumPaymentRepository paymentRepository;
    private final PolicyService policyService;

    public PaymentService(CustomerPolicyRepository policyRepository,
                          PremiumPaymentRepository paymentRepository,
                          PolicyService policyService) {
        this.policyRepository = policyRepository;
        this.paymentRepository = paymentRepository;
        this.policyService = policyService;
    }

    /**
     * @Transactional: all selected installments are paid together, or none at all.
     * If any rule fails, everything is rolled back.
     */
    @Transactional
    public PaymentResponse makePayment(PaymentRequest request) {
        // Lock the policy row so two payments for the same policy cannot run at the same time.
        // A second request waits here until the first one has finished (committed).
        CustomerPolicy policy = policyRepository.findForUpdate(request.policyNumber().trim())
                .orElseThrow(() -> new ResourceNotFoundException("No policy found with identifier " + request.policyNumber()));
        policyService.checkAccess(policy);

        // Rule 7: was this exact request already processed? Then return the first result, charge nothing.
        String referencePrefix = transactionReferencePrefix(request.idempotencyKey());
        List<PremiumPayment> previousPayments = paymentRepository.findByTransactionReferenceStartingWithOrderByPaymentIdAsc(referencePrefix);
        if (!previousPayments.isEmpty()) {
            return replayPreviousPayment(policy, previousPayments);
        }

        LocalDate today = LocalDate.now();
        List<Long> selectedIds = request.installmentIds().stream().distinct().toList();

        // All unpaid installments, oldest first (the list is ordered by installment number)
        List<PremiumInstallment> unpaid = policy.getInstallments().stream()
                .filter(installment -> installment.getPaymentStatus() != PaymentStatus.PAID)
                .toList();

        validateSelection(selectedIds, unpaid, request.amount());

        // The selected installments are exactly the first N unpaid ones (checked above)
        List<PremiumInstallment> toPay = unpaid.subList(0, selectedIds.size());

        List<PaymentReceipt> receipts = new ArrayList<>();
        for (PremiumInstallment installment : toPay) {
            String transactionReference = referencePrefix + installment.getInstallmentNumber();
            receipts.add(payInstallment(installment, request.amount(), request.paymentMethod(), today, transactionReference));
        }

        String message = receipts.size() == 1
                ? "Payment successful for installment #" + receipts.get(0).installmentNumber() + "."
                : "Payment successful for " + receipts.size() + " installments.";

        return new PaymentResponse(message, false, receipts, policyService.buildPolicyDetails(policy));
    }

    /** Payment history of one policy, newest first. Customers only see their own policies. */
    @Transactional(readOnly = true)
    public List<PaymentHistoryResponse> getPaymentHistory(String policyNumber) {
        CustomerPolicy policy = policyRepository.findByPolicyNumberIgnoreCase(policyNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("No policy found with identifier " + policyNumber));
        policyService.checkAccess(policy);

        return paymentRepository.findByInstallmentPolicyPolicyIdOrderByPaymentDateDescPaymentIdDesc(policy.getPolicyId())
                .stream()
                .map(PaymentHistoryResponse::from)
                .toList();
    }

    /**
     * All transaction references of one payment request start with the same prefix:
     *   TXN-<idempotency key without dashes>-<installment number>, e.g. TXN-3F9A...C21-12 (max 41 characters)
     * Without a key (old clients), a random prefix is used, so there is no retry protection.
     */
    private String transactionReferencePrefix(String idempotencyKey) {
        String key = (idempotencyKey != null) ? idempotencyKey : UUID.randomUUID().toString();
        return "TXN-" + key.replace("-", "").toUpperCase() + "-";
    }

    /** The same request arrived again: show the receipts of the first time, nothing new is charged. */
    private PaymentResponse replayPreviousPayment(CustomerPolicy policy, List<PremiumPayment> previousPayments) {
        boolean samePolicy = previousPayments.stream()
                .allMatch(payment -> payment.getInstallment().getPolicy().getPolicyId().equals(policy.getPolicyId()));
        if (!samePolicy) {
            throw new BusinessRuleException("This payment request was already used for another policy. Please try again.");
        }

        List<PaymentReceipt> receipts = previousPayments.stream()
                .map(payment -> new PaymentReceipt(
                        payment.getInstallment().getInstallmentNumber(),
                        payment.getTransactionReference(),
                        payment.getReceiptNumber(),
                        payment.getPaymentDate(),
                        payment.getPremiumPaid(),
                        payment.getPenaltyPaid(),
                        payment.getInstallment().getPaymentStatus()))
                .toList();

        return new PaymentResponse("This payment was already processed. No new charge was made.",
                true, receipts, policyService.buildPolicyDetails(policy));
    }

    private void validateSelection(List<Long> selectedIds, List<PremiumInstallment> unpaid, BigDecimal customAmount) {
        if (unpaid.isEmpty()) {
            throw new BusinessRuleException("All installments of this policy are already paid.");
        }

        // Rule 1: every selected id must be an unpaid installment of THIS policy
        List<Long> unpaidIds = unpaid.stream().map(PremiumInstallment::getInstallmentId).toList();
        for (Long id : selectedIds) {
            if (!unpaidIds.contains(id)) {
                throw new BusinessRuleException("Installment " + id + " is already paid or does not belong to this policy.");
            }
        }

        // Rule 2: oldest first - the selected ones must be the first N unpaid installments
        List<Long> oldestIds = unpaidIds.subList(0, selectedIds.size());
        if (!new HashSet<>(oldestIds).equals(new HashSet<>(selectedIds))) {
            throw new BusinessRuleException("Please pay installments in order. Start with installment #"
                    + unpaid.get(0).getInstallmentNumber() + ".");
        }

        // Rule 3: a custom (partial) amount only for one installment
        if (customAmount != null && selectedIds.size() > 1) {
            throw new BusinessRuleException("A custom amount is allowed only when one installment is selected.");
        }
    }

    private PaymentReceipt payInstallment(PremiumInstallment installment, BigDecimal customAmount,
                                          String paymentMethod, LocalDate today, String transactionReference) {
        // Rule 5: charge the late penalty once, on the premium still outstanding
        // (penaltyFor keeps an already charged penalty unchanged)
        installment.setPenaltyAmount(PremiumCalculator.penaltyFor(installment, today));

        BigDecimal outstanding = installment.getOutstandingAmount();
        BigDecimal amount = (customAmount != null) ? customAmount : outstanding;

        // Rule 4: never pay more than the outstanding amount
        if (amount.compareTo(outstanding) > 0) {
            throw new BusinessRuleException("Amount " + amount + " is more than the outstanding amount "
                    + outstanding + " for installment #" + installment.getInstallmentNumber() + ".");
        }

        // Rule 6: split the amount - penalty first, then premium
        BigDecimal penaltyAlreadyPaid = paymentRepository.sumPenaltyPaidByInstallmentId(installment.getInstallmentId());
        BigDecimal penaltyStillDue = installment.getPenaltyAmount().subtract(penaltyAlreadyPaid).max(BigDecimal.ZERO);
        BigDecimal penaltyPart = amount.min(penaltyStillDue);
        BigDecimal premiumPart = amount.subtract(penaltyPart);

        // The database requires premium_paid > 0 for every payment row
        if (premiumPart.signum() <= 0) {
            throw new BusinessRuleException("Amount must be more than the pending late penalty of " + penaltyStillDue + ".");
        }

        // Update the installment
        installment.setAmountPaid(installment.getAmountPaid().add(amount));
        PaymentStatus newStatus = installment.getOutstandingAmount().signum() == 0
                ? PaymentStatus.PAID
                : PaymentStatus.PARTIALLY_PAID;
        installment.setPaymentStatus(newStatus);

        // Save the payment in the history table (rows are never changed afterwards)
        PremiumPayment payment = new PremiumPayment();
        payment.setInstallment(installment);
        payment.setReceiptNumber(generateReceiptNumber());
        payment.setTransactionReference(transactionReference);
        payment.setPaymentDate(today);
        payment.setPremiumPaid(premiumPart);
        payment.setPenaltyPaid(penaltyPart);
        payment.setPaymentMethod(paymentMethod);
        paymentRepository.save(payment);

        return new PaymentReceipt(
                installment.getInstallmentNumber(),
                payment.getTransactionReference(),
                payment.getReceiptNumber(),
                today,
                premiumPart,
                penaltyPart,
                newStatus);
    }

    /** e.g. REC-3F9A1C2B7D4E */
    private String generateReceiptNumber() {
        return "REC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}
