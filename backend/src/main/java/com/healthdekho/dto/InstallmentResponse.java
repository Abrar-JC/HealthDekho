package com.healthdekho.dto;

import com.healthdekho.entity.PaymentStatus;
import com.healthdekho.entity.PremiumInstallment;
import com.healthdekho.service.PremiumCalculator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/** One row of the premium payment schedule (FR-4 B). */
public record InstallmentResponse(
        Long installmentId,
        Integer installmentNumber,
        YearMonth premiumPeriod,      // e.g. 2026-03 (the month this premium is for)
        BigDecimal premiumAmount,
        BigDecimal penaltyAmount,
        BigDecimal amountPaid,
        BigDecimal amountDueToday,    // what the user must pay today to clear it (includes penalty if late)
        LocalDate dueDate,
        LocalDate gracePeriodEndDate,
        PaymentStatus paymentStatus,
        boolean payable               // true = show a checkbox
) {
    public static InstallmentResponse from(PremiumInstallment installment, LocalDate today) {
        PaymentStatus status = installment.getCurrentStatus(today);

        // Java switch expression: only unpaid installments can be selected for payment
        boolean payable = switch (status) {
            case PAID -> false;
            case PENDING, PARTIALLY_PAID, OVERDUE -> true;
        };

        return new InstallmentResponse(
                installment.getInstallmentId(),
                installment.getInstallmentNumber(),
                YearMonth.from(installment.getDueDate()),
                installment.getPremiumAmount(),
                PremiumCalculator.penaltyFor(installment, today),
                installment.getAmountPaid(),
                PremiumCalculator.amountDueOn(installment, today),
                installment.getDueDate(),
                installment.getGracePeriodEndDate(),
                status,
                payable);
    }
}
