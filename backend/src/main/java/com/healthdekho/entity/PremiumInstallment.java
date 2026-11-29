package com.healthdekho.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Maps to the "premium_installments" table - one scheduled premium of a policy.
 *
 * Money columns:
 *   premiumAmount - the scheduled premium
 *   penaltyAmount - late penalty charged (0 if paid on time)
 *   amountPaid    - everything paid so far (premium + penalty)
 */
@Entity
@Table(name = "premium_installments")
public class PremiumInstallment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "installment_id")
    private Long installmentId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "policy_id")
    private CustomerPolicy policy;

    @Column(name = "installment_number", nullable = false)
    private Integer installmentNumber;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "grace_period_end_date", nullable = false)
    private LocalDate gracePeriodEndDate;

    @Column(name = "premium_amount", nullable = false)
    private BigDecimal premiumAmount;

    @Column(name = "penalty_amount")
    private BigDecimal penaltyAmount = BigDecimal.ZERO;

    @Column(name = "amount_paid")
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status")
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    /** Total amount for this installment = premium + penalty. */
    public BigDecimal getTotalDue() {
        return premiumAmount.add(penaltyAmount);
    }

    /** Amount still to be paid = premium + penalty - already paid. */
    public BigDecimal getOutstandingAmount() {
        return getTotalDue().subtract(amountPaid);
    }

    /**
     * The status shown to the user TODAY.
     * The stored status can be out of date (e.g. a PENDING installment whose
     * grace period ended yesterday), so OVERDUE is worked out from the dates.
     */
    public PaymentStatus getCurrentStatus(LocalDate today) {
        if (paymentStatus == PaymentStatus.PAID) {
            return PaymentStatus.PAID;
        }
        if (today.isAfter(gracePeriodEndDate)) {
            return PaymentStatus.OVERDUE;
        }
        return amountPaid.signum() > 0 ? PaymentStatus.PARTIALLY_PAID : PaymentStatus.PENDING;
    }

    // ----- Getters and setters -----

    public Long getInstallmentId() { return installmentId; }
    public void setInstallmentId(Long installmentId) { this.installmentId = installmentId; }

    public CustomerPolicy getPolicy() { return policy; }
    public void setPolicy(CustomerPolicy policy) { this.policy = policy; }

    public Integer getInstallmentNumber() { return installmentNumber; }
    public void setInstallmentNumber(Integer installmentNumber) { this.installmentNumber = installmentNumber; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public LocalDate getGracePeriodEndDate() { return gracePeriodEndDate; }
    public void setGracePeriodEndDate(LocalDate gracePeriodEndDate) { this.gracePeriodEndDate = gracePeriodEndDate; }

    public BigDecimal getPremiumAmount() { return premiumAmount; }
    public void setPremiumAmount(BigDecimal premiumAmount) { this.premiumAmount = premiumAmount; }

    public BigDecimal getPenaltyAmount() { return penaltyAmount; }
    public void setPenaltyAmount(BigDecimal penaltyAmount) { this.penaltyAmount = penaltyAmount; }

    public BigDecimal getAmountPaid() { return amountPaid; }
    public void setAmountPaid(BigDecimal amountPaid) { this.amountPaid = amountPaid; }

    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(PaymentStatus paymentStatus) { this.paymentStatus = paymentStatus; }
}
