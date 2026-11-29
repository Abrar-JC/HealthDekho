package com.healthdekho.dto;

import com.healthdekho.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Details of one payment that was just recorded. */
public record PaymentReceipt(
        Integer installmentNumber,
        String transactionReference,
        String receiptNumber,
        LocalDate paymentDate,
        BigDecimal premiumPaid,
        BigDecimal penaltyPaid,
        PaymentStatus newStatus
) {
}
