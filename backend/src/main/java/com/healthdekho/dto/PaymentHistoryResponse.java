package com.healthdekho.dto;

import com.healthdekho.entity.PremiumPayment;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One row of the payment history of a policy (GET /api/payments?policyNumber=...). */
public record PaymentHistoryResponse(
        String transactionReference,
        String receiptNumber,
        Integer installmentNumber,
        LocalDate paymentDate,
        BigDecimal premiumPaid,
        BigDecimal penaltyPaid,
        BigDecimal totalPaid,
        String paymentMethod
) {
    public static PaymentHistoryResponse from(PremiumPayment payment) {
        return new PaymentHistoryResponse(
                payment.getTransactionReference(),
                payment.getReceiptNumber(),
                payment.getInstallment().getInstallmentNumber(),
                payment.getPaymentDate(),
                payment.getPremiumPaid(),
                payment.getPenaltyPaid(),
                payment.getPremiumPaid().add(payment.getPenaltyPaid()),
                payment.getPaymentMethod());
    }
}
