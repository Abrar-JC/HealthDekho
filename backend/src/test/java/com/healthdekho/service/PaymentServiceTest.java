package com.healthdekho.service;

import com.healthdekho.dto.PaymentHistoryResponse;
import com.healthdekho.dto.PaymentReceipt;
import com.healthdekho.dto.PaymentRequest;
import com.healthdekho.dto.PaymentResponse;
import com.healthdekho.entity.*;
import com.healthdekho.exception.BusinessRuleException;
import com.healthdekho.exception.ResourceNotFoundException;
import com.healthdekho.repository.CustomerPolicyRepository;
import com.healthdekho.repository.PremiumPaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Unit tests for PaymentService (FR-4 C): order of payment, partial payments, overpayment,
 * late penalty and "the same request is never charged twice".
 */
@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final String POLICY_NUMBER = "HDK-2026-1001";
    private static final String REQUEST_KEY = "3f9a1c2b-7d4e-4a11-9b22-0c3d4e5f6a7b";
    private static final String REFERENCE_PREFIX = "TXN-3F9A1C2B7D4E4A119B220C3D4E5F6A7B-";

    @Mock
    private CustomerPolicyRepository policyRepository;
    @Mock
    private PremiumPaymentRepository paymentRepository;
    @Mock
    private PolicyService policyService;

    @InjectMocks
    private PaymentService paymentService;

    private final LocalDate today = LocalDate.now();
    private Customer rahul;
    private InsuranceProduct health;   // monthly premium 1200

    @BeforeEach
    void setUp() {
        rahul = TestData.customer(1L, "Rahul Sharma", today.minusYears(36), "rahul@gmail.com");
        health = TestData.product(10L, "HEALTH001", 1, PremiumFrequency.MONTHLY, "1200", 18, 65);
    }

    /** Policy with 3 monthly installments (ids 1, 2, 3) starting on the given date. */
    private CustomerPolicy policyStartingOn(LocalDate startDate) {
        CustomerPolicy policy = TestData.policy(100L, POLICY_NUMBER, rahul, health, startDate, 3);
        when(policyRepository.findForUpdate(POLICY_NUMBER)).thenReturn(Optional.of(policy));
        return policy;
    }

    private void noPenaltyPaidYet() {
        when(paymentRepository.sumPenaltyPaidByInstallmentId(anyLong())).thenReturn(BigDecimal.ZERO);
    }

    private PaymentRequest request(List<Long> installmentIds, String amount) {
        return new PaymentRequest(POLICY_NUMBER, installmentIds, amount == null ? null : new BigDecimal(amount),
                "UPI", REQUEST_KEY);
    }

    // ---------------- successful payments ----------------

    @Test
    void paysOneInstallmentInFull() {
        CustomerPolicy policy = policyStartingOn(today);
        noPenaltyPaidYet();

        PaymentResponse response = paymentService.makePayment(request(List.of(1L), null));

        PaymentReceipt receipt = response.receipts().get(0);
        assertThat(response.alreadyProcessed()).isFalse();
        assertThat(response.message()).contains("installment #1");
        assertThat(receipt.premiumPaid()).isEqualByComparingTo("1200");
        assertThat(receipt.penaltyPaid()).isEqualByComparingTo("0");
        assertThat(receipt.newStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(receipt.transactionReference()).isEqualTo(REFERENCE_PREFIX + "1");
        assertThat(receipt.receiptNumber()).matches("REC-[0-9A-F]{12}");
        assertThat(policy.getInstallments().get(0).getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        verify(policyService).checkAccess(policy);           // ownership is always checked
        verify(paymentRepository).save(any(PremiumPayment.class));
    }

    @Test
    void paysSeveralInstallmentsTogether() {
        policyStartingOn(today);
        noPenaltyPaidYet();

        PaymentResponse response = paymentService.makePayment(request(List.of(1L, 2L), null));

        assertThat(response.receipts()).hasSize(2);
        assertThat(response.message()).contains("2 installments");
        verify(paymentRepository, times(2)).save(any(PremiumPayment.class));
    }

    @Test
    void partialPaymentMarksInstallmentPartiallyPaid() {
        CustomerPolicy policy = policyStartingOn(today);
        noPenaltyPaidYet();

        PaymentResponse response = paymentService.makePayment(request(List.of(1L), "500"));

        assertThat(response.receipts().get(0).newStatus()).isEqualTo(PaymentStatus.PARTIALLY_PAID);
        assertThat(policy.getInstallments().get(0).getAmountPaid()).isEqualByComparingTo("500");
        assertThat(policy.getInstallments().get(0).getOutstandingAmount()).isEqualByComparingTo("700");
    }

    @Test
    void latePaymentChargesTenPercentPenaltyFirst() {
        // Started 3 months ago -> installment 1's grace period ended 2 months ago
        CustomerPolicy policy = policyStartingOn(today.minusMonths(3));
        noPenaltyPaidYet();

        PaymentReceipt receipt = paymentService.makePayment(request(List.of(1L), null)).receipts().get(0);

        assertThat(receipt.penaltyPaid()).isEqualByComparingTo("120.00");   // 10% of 1200
        assertThat(receipt.premiumPaid()).isEqualByComparingTo("1200");
        assertThat(receipt.newStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(policy.getInstallments().get(0).getPenaltyAmount()).isEqualByComparingTo("120.00");
    }

    // ---------------- rejected payments ----------------

    @Test
    void rejectsOverpayment() {
        policyStartingOn(today);

        assertThatThrownBy(() -> paymentService.makePayment(request(List.of(1L), "1500")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("more than the outstanding amount");
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void rejectsAmountThatDoesNotCoverTheLatePenalty() {
        policyStartingOn(today.minusMonths(3));
        noPenaltyPaidYet();

        assertThatThrownBy(() -> paymentService.makePayment(request(List.of(1L), "100")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("pending late penalty");
    }

    @Test
    void rejectsPayingInstallmentsOutOfOrder() {
        policyStartingOn(today);

        assertThatThrownBy(() -> paymentService.makePayment(request(List.of(2L), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("pay installments in order");
    }

    @Test
    void rejectsCustomAmountForSeveralInstallments() {
        policyStartingOn(today);

        assertThatThrownBy(() -> paymentService.makePayment(request(List.of(1L, 2L), "500")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("only when one installment");
    }

    @Test
    void rejectsInstallmentThatIsAlreadyPaid() {
        CustomerPolicy policy = policyStartingOn(today);
        TestData.markPaid(policy.getInstallments().get(0));

        assertThatThrownBy(() -> paymentService.makePayment(request(List.of(1L), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already paid or does not belong");
    }

    @Test
    void rejectsPaymentWhenEverythingIsPaid() {
        CustomerPolicy policy = policyStartingOn(today);
        policy.getInstallments().forEach(TestData::markPaid);

        assertThatThrownBy(() -> paymentService.makePayment(request(List.of(1L), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already paid");
    }

    @Test
    void unknownPolicyGivesNotFound() {
        when(policyRepository.findForUpdate(POLICY_NUMBER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.makePayment(request(List.of(1L), null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------------- idempotency: the same request twice ----------------

    @Test
    void sameRequestSentTwiceIsNotChargedAgain() {
        CustomerPolicy policy = policyStartingOn(today);
        PremiumInstallment first = policy.getInstallments().get(0);
        TestData.markPaid(first);
        PremiumPayment earlierPayment = payment(first, REFERENCE_PREFIX + "1");
        when(paymentRepository.findByTransactionReferenceStartingWithOrderByPaymentIdAsc(REFERENCE_PREFIX))
                .thenReturn(List.of(earlierPayment));

        PaymentResponse response = paymentService.makePayment(request(List.of(1L), null));

        assertThat(response.alreadyProcessed()).isTrue();
        assertThat(response.receipts()).extracting(PaymentReceipt::receiptNumber).containsExactly("REC-OLD");
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void requestKeyUsedForAnotherPolicyIsRejected() {
        policyStartingOn(today);
        CustomerPolicy otherPolicy = TestData.policy(200L, "HDK-2026-2002", rahul, health, today, 1);
        PremiumPayment otherPayment = payment(otherPolicy.getInstallments().get(0), REFERENCE_PREFIX + "1");
        when(paymentRepository.findByTransactionReferenceStartingWithOrderByPaymentIdAsc(REFERENCE_PREFIX))
                .thenReturn(List.of(otherPayment));

        assertThatThrownBy(() -> paymentService.makePayment(request(List.of(1L), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("another policy");
    }

    // ---------------- payment history ----------------

    @Test
    void paymentHistoryShowsPremiumPlusPenalty() {
        CustomerPolicy policy = TestData.policy(100L, POLICY_NUMBER, rahul, health, today, 3);
        PremiumPayment payment = payment(policy.getInstallments().get(0), REFERENCE_PREFIX + "1");
        payment.setPenaltyPaid(new BigDecimal("120"));
        when(policyRepository.findByPolicyNumberIgnoreCase(POLICY_NUMBER)).thenReturn(Optional.of(policy));
        when(paymentRepository.findByInstallmentPolicyPolicyIdOrderByPaymentDateDescPaymentIdDesc(100L))
                .thenReturn(List.of(payment));

        List<PaymentHistoryResponse> history = paymentService.getPaymentHistory(POLICY_NUMBER);

        assertThat(history).hasSize(1);
        assertThat(history.get(0).totalPaid()).isEqualByComparingTo("1320");
        verify(policyService).checkAccess(policy);
    }

    private PremiumPayment payment(PremiumInstallment installment, String transactionReference) {
        PremiumPayment payment = new PremiumPayment();
        payment.setInstallment(installment);
        payment.setReceiptNumber("REC-OLD");
        payment.setTransactionReference(transactionReference);
        payment.setPaymentDate(today);
        payment.setPremiumPaid(new BigDecimal("1200"));
        payment.setPenaltyPaid(BigDecimal.ZERO);
        payment.setPaymentMethod("UPI");
        return payment;
    }
}
