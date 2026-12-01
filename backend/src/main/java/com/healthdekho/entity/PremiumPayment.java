package com.healthdekho.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Maps to the "premium_payments" table - one payment transaction (history).
 * Rows are only ever inserted, never changed, so the payment history stays accurate.
 * @Immutable: Hibernate never sends an UPDATE for this entity.
 */
@Entity
@Immutable
@Table(name = "premium_payments")
public class PremiumPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_id")
    private Long paymentId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "installment_id")
    private PremiumInstallment installment;

    @Column(name = "receipt_number", nullable = false)
    private String receiptNumber;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    @Column(name = "premium_paid", nullable = false)
    private BigDecimal premiumPaid;

    @Column(name = "penalty_paid")
    private BigDecimal penaltyPaid = BigDecimal.ZERO;

    @Column(name = "payment_method")
    private String paymentMethod;

    @Column(name = "transaction_reference", unique = true)
    private String transactionReference;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // ----- Getters and setters -----

    public Long getPaymentId() { return paymentId; }

    public PremiumInstallment getInstallment() { return installment; }
    public void setInstallment(PremiumInstallment installment) { this.installment = installment; }

    public String getReceiptNumber() { return receiptNumber; }
    public void setReceiptNumber(String receiptNumber) { this.receiptNumber = receiptNumber; }

    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }

    public BigDecimal getPremiumPaid() { return premiumPaid; }
    public void setPremiumPaid(BigDecimal premiumPaid) { this.premiumPaid = premiumPaid; }

    public BigDecimal getPenaltyPaid() { return penaltyPaid; }
    public void setPenaltyPaid(BigDecimal penaltyPaid) { this.penaltyPaid = penaltyPaid; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getTransactionReference() { return transactionReference; }
    public void setTransactionReference(String transactionReference) { this.transactionReference = transactionReference; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
