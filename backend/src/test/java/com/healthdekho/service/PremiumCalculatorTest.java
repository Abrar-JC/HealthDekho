package com.healthdekho.service;

import com.healthdekho.entity.PremiumFrequency;
import com.healthdekho.entity.PremiumInstallment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the business calculations. No Spring, no database - they run in milliseconds.
 * The expected values match the sample data in V2__seed_data.sql.
 */
class PremiumCalculatorTest {

    @Test
    void ageIsCompletedYears() {
        LocalDate dob = LocalDate.of(1990, 5, 15);
        assertEquals(36, PremiumCalculator.calculateAge(dob, LocalDate.of(2026, 11, 30)));
        // one day before the birthday -> still 35
        assertEquals(35, PremiumCalculator.calculateAge(dob, LocalDate.of(2026, 5, 14)));
    }

    @Test
    void maturityDateIsStartPlusTerm() {
        // HDK-2026-1001: 2026-01-01 + 5 years
        assertEquals(LocalDate.of(2031, 1, 1),
                PremiumCalculator.calculateMaturityDate(LocalDate.of(2026, 1, 1), 5));
    }

    @Test
    void numberOfInstallmentsDependsOnFrequency() {
        assertEquals(60, PremiumCalculator.numberOfInstallments(PremiumFrequency.MONTHLY, 5));
        assertEquals(40, PremiumCalculator.numberOfInstallments(PremiumFrequency.QUARTERLY, 10));
        assertEquals(10, PremiumCalculator.numberOfInstallments(PremiumFrequency.HALF_YEARLY, 5));
        assertEquals(1, PremiumCalculator.numberOfInstallments(PremiumFrequency.YEARLY, 1));
    }

    @Test
    void totalPremiumMatchesSampleData() {
        // HEALTH001: 1200 monthly for 5 years = 72000
        assertEquals(new BigDecimal("72000.00"),
                PremiumCalculator.calculateTotalPremium(new BigDecimal("1200"), PremiumFrequency.MONTHLY, 5));
        // LIFE001: 850 monthly for 10 years = 102000
        assertEquals(new BigDecimal("102000.00"),
                PremiumCalculator.calculateTotalPremium(new BigDecimal("850"), PremiumFrequency.MONTHLY, 10));
    }

    @Test
    void dueDatesFollowFrequency() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        assertEquals(start, PremiumCalculator.calculateDueDate(start, PremiumFrequency.MONTHLY, 1));
        assertEquals(LocalDate.of(2026, 3, 1), PremiumCalculator.calculateDueDate(start, PremiumFrequency.MONTHLY, 3));
        assertEquals(LocalDate.of(2026, 7, 1), PremiumCalculator.calculateDueDate(start, PremiumFrequency.QUARTERLY, 3));
        assertEquals(LocalDate.of(2027, 1, 1), PremiumCalculator.calculateDueDate(start, PremiumFrequency.YEARLY, 2));
    }

    @Test
    void monthEndDueDatesDoNotOverflow() {
        // Jan 31 + 1 month = Feb 28 (Java clamps to the last valid day)
        assertEquals(LocalDate.of(2026, 2, 28),
                PremiumCalculator.calculateDueDate(LocalDate.of(2026, 1, 31), PremiumFrequency.MONTHLY, 2));
    }

    @Test
    void gracePeriodIsOneMonth() {
        assertEquals(LocalDate.of(2026, 4, 1), PremiumCalculator.calculateGracePeriodEnd(LocalDate.of(2026, 3, 1)));
    }

    @Test
    void paymentIsLateOnlyAfterGracePeriodEnd() {
        LocalDate graceEnd = LocalDate.of(2026, 4, 1);
        assertFalse(PremiumCalculator.isLate(graceEnd, LocalDate.of(2026, 4, 1))); // last day of grace -> not late
        assertTrue(PremiumCalculator.isLate(graceEnd, LocalDate.of(2026, 4, 2)));
    }

    @Test
    void penaltyIsTenPercentOfFullPremium() {
        // Sample payment REC-1003: 850 paid late -> 85 penalty
        assertEquals(new BigDecimal("85.00"), PremiumCalculator.calculateLatePenalty(new BigDecimal("850")));
    }

    @Test
    void amountDueIncludesPenaltyOnlyWhenLate() {
        PremiumInstallment installment = installment("1000.00", "400.00", LocalDate.of(2026, 3, 1));

        // On time: 1000 - 400 = 600
        assertEquals(new BigDecimal("600.00"), PremiumCalculator.amountDueOn(installment, LocalDate.of(2026, 3, 20)));

        // Late: 1000 + 100 (10% of FULL premium) - 400 = 700
        assertEquals(new BigDecimal("700.00"), PremiumCalculator.amountDueOn(installment, LocalDate.of(2026, 5, 1)));
    }

    @Test
    void penaltyIsChargedOnlyOnce() {
        PremiumInstallment installment = installment("1000.00", "0.00", LocalDate.of(2026, 3, 1));
        installment.setPenaltyAmount(new BigDecimal("100.00")); // already charged earlier

        // Paying even later must not add a second penalty
        assertEquals(new BigDecimal("100.00"), PremiumCalculator.penaltyFor(installment, LocalDate.of(2026, 12, 1)));
    }

    private PremiumInstallment installment(String premium, String paid, LocalDate dueDate) {
        PremiumInstallment installment = new PremiumInstallment();
        installment.setPremiumAmount(new BigDecimal(premium));
        installment.setAmountPaid(new BigDecimal(paid));
        installment.setPenaltyAmount(BigDecimal.ZERO);
        installment.setDueDate(dueDate);
        installment.setGracePeriodEndDate(PremiumCalculator.calculateGracePeriodEnd(dueDate));
        return installment;
    }
}
