package com.healthdekho.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests how the status shown to the user is worked out from the dates. */
class PremiumInstallmentTest {

    private PremiumInstallment installment(String paid, PaymentStatus storedStatus) {
        PremiumInstallment installment = new PremiumInstallment();
        installment.setPremiumAmount(new BigDecimal("1000.00"));
        installment.setAmountPaid(new BigDecimal(paid));
        installment.setDueDate(LocalDate.of(2026, 3, 1));
        installment.setGracePeriodEndDate(LocalDate.of(2026, 4, 1));
        installment.setPaymentStatus(storedStatus);
        return installment;
    }

    @Test
    void unpaidWithinGraceIsPending() {
        assertEquals(PaymentStatus.PENDING,
                installment("0.00", PaymentStatus.PENDING).getCurrentStatus(LocalDate.of(2026, 3, 15)));
    }

    @Test
    void partlyPaidWithinGraceIsPartiallyPaid() {
        assertEquals(PaymentStatus.PARTIALLY_PAID,
                installment("400.00", PaymentStatus.PARTIALLY_PAID).getCurrentStatus(LocalDate.of(2026, 3, 15)));
    }

    @Test
    void unpaidAfterGraceIsOverdue() {
        assertEquals(PaymentStatus.OVERDUE,
                installment("0.00", PaymentStatus.PENDING).getCurrentStatus(LocalDate.of(2026, 4, 2)));
    }

    @Test
    void paidStaysPaid() {
        assertEquals(PaymentStatus.PAID,
                installment("1000.00", PaymentStatus.PAID).getCurrentStatus(LocalDate.of(2027, 1, 1)));
    }

    @Test
    void frequencySwitchExpression() {
        assertEquals(12, PremiumFrequency.MONTHLY.installmentsPerYear());
        assertEquals(3, PremiumFrequency.QUARTERLY.monthsBetweenInstallments());
        assertEquals(6, PremiumFrequency.HALF_YEARLY.monthsBetweenInstallments());
    }
}
