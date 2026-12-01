package com.healthdekho.service;

import com.healthdekho.entity.PaymentStatus;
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

    // ----- Maturity date: start + term - 1 day (inclusive convention) -----

    @Test
    void maturityDateIsStartPlusTermMinusOneDay() {
        // Assessment example: 2026-11-20 + 20 years - 1 day
        assertEquals(LocalDate.of(2046, 11, 19),
                PremiumCalculator.calculateMaturityDate(LocalDate.of(2026, 11, 20), 20));
        // Start of the year -> ends on the last day of the year before the anniversary
        assertEquals(LocalDate.of(2030, 12, 31),
                PremiumCalculator.calculateMaturityDate(LocalDate.of(2026, 1, 1), 5));
    }

    @Test
    void maturityDateHandlesLeapYears() {
        // 2028 is a leap year: the day before 2028-03-01 is Feb 29
        assertEquals(LocalDate.of(2028, 2, 29),
                PremiumCalculator.calculateMaturityDate(LocalDate.of(2026, 3, 1), 2));
        // Start on Feb 29, end year is also a leap year: 2044-02-29 - 1 day
        assertEquals(LocalDate.of(2044, 2, 28),
                PremiumCalculator.calculateMaturityDate(LocalDate.of(2024, 2, 29), 20));
        // Start on Feb 29, end year is NOT a leap year: Java clamps to Feb 28, then - 1 day
        assertEquals(LocalDate.of(2025, 2, 27),
                PremiumCalculator.calculateMaturityDate(LocalDate.of(2024, 2, 29), 1));
    }

    @Test
    void maturityDateHandlesMonthEnd() {
        assertEquals(LocalDate.of(2027, 1, 30),
                PremiumCalculator.calculateMaturityDate(LocalDate.of(2026, 1, 31), 1));
        assertEquals(LocalDate.of(2036, 12, 30),
                PremiumCalculator.calculateMaturityDate(LocalDate.of(2026, 12, 31), 10));
    }

    @Test
    void lastInstallmentIsAlwaysDueBeforeMaturity() {
        // For every frequency, the schedule must fit inside the policy period
        LocalDate[] starts = {LocalDate.of(2026, 11, 20), LocalDate.of(2026, 1, 31), LocalDate.of(2024, 2, 29)};
        for (LocalDate start : starts) {
            for (PremiumFrequency frequency : PremiumFrequency.values()) {
                int term = 20;
                int count = PremiumCalculator.numberOfInstallments(frequency, term);
                LocalDate lastDue = PremiumCalculator.calculateDueDate(start, frequency, count);
                LocalDate maturity = PremiumCalculator.calculateMaturityDate(start, term);
                assertTrue(lastDue.isBefore(maturity), frequency + " from " + start);
            }
        }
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
    void totalPremiumForEveryFrequency() {
        BigDecimal premium = new BigDecimal("1000");
        assertEquals(new BigDecimal("240000.00"), PremiumCalculator.calculateTotalPremium(premium, PremiumFrequency.MONTHLY, 20));
        assertEquals(new BigDecimal("80000.00"), PremiumCalculator.calculateTotalPremium(premium, PremiumFrequency.QUARTERLY, 20));
        assertEquals(new BigDecimal("40000.00"), PremiumCalculator.calculateTotalPremium(premium, PremiumFrequency.HALF_YEARLY, 20));
        assertEquals(new BigDecimal("20000.00"), PremiumCalculator.calculateTotalPremium(premium, PremiumFrequency.YEARLY, 20));
    }

    // ----- Late penalty: 10% of the OUTSTANDING premium, charged once -----

    @Test
    void penaltyIsTenPercentOfOutstandingPremium() {
        assertEquals(new BigDecimal("85.00"), PremiumCalculator.calculateLatePenalty(new BigDecimal("850")));
        assertEquals(new BigDecimal("75.00"), PremiumCalculator.calculateLatePenalty(new BigDecimal("750")));
    }

    @Test
    void penaltyUsesOutstandingPremiumAfterPartialPayment() {
        // Requirement example: premium 1250, 500 already paid, rest paid late
        PremiumInstallment installment = installment("1250.00", "500.00", LocalDate.of(2026, 3, 1));
        LocalDate late = LocalDate.of(2026, 5, 1);

        assertEquals(new BigDecimal("75.00"), PremiumCalculator.penaltyFor(installment, late));        // 10% of 750
        assertEquals(new BigDecimal("825.00"), PremiumCalculator.amountDueOn(installment, late));      // 750 + 75
    }

    @Test
    void amountDueIncludesPenaltyOnlyWhenLate() {
        PremiumInstallment installment = installment("1000.00", "400.00", LocalDate.of(2026, 3, 1));

        // On time (and on the last day of the grace period): 1000 - 400 = 600
        assertEquals(new BigDecimal("600.00"), PremiumCalculator.amountDueOn(installment, LocalDate.of(2026, 3, 20)));
        assertEquals(new BigDecimal("600.00"), PremiumCalculator.amountDueOn(installment, LocalDate.of(2026, 4, 1)));

        // Late: 600 outstanding + 60 penalty (10% of 600) = 660
        assertEquals(new BigDecimal("660.00"), PremiumCalculator.amountDueOn(installment, LocalDate.of(2026, 5, 1)));
    }

    @Test
    void unpaidInstallmentGetsPenaltyOnFullPremium() {
        PremiumInstallment installment = installment("850.00", "0.00", LocalDate.of(2026, 3, 1));
        assertEquals(new BigDecimal("85.00"), PremiumCalculator.penaltyFor(installment, LocalDate.of(2026, 6, 1)));
        assertEquals(new BigDecimal("935.00"), PremiumCalculator.amountDueOn(installment, LocalDate.of(2026, 6, 1)));
    }

    @Test
    void fullyPaidInstallmentNeverGetsANewPenalty() {
        PremiumInstallment installment = installment("1000.00", "1000.00", LocalDate.of(2026, 3, 1));
        installment.setPaymentStatus(PaymentStatus.PAID);

        assertEquals(BigDecimal.ZERO, PremiumCalculator.penaltyFor(installment, LocalDate.of(2027, 1, 1)));
        assertEquals(new BigDecimal("0.00"), PremiumCalculator.amountDueOn(installment, LocalDate.of(2027, 1, 1)));
    }

    @Test
    void partialPaymentAfterPenaltyKeepsTheSamePenalty() {
        // Penalty of 75 was charged; 300 was then paid (75 penalty + 225 premium)
        PremiumInstallment installment = installment("1250.00", "800.00", LocalDate.of(2026, 3, 1));
        installment.setPenaltyAmount(new BigDecimal("75.00"));

        // Still due: 1250 + 75 - 800 = 525, no second penalty even much later
        assertEquals(new BigDecimal("75.00"), PremiumCalculator.penaltyFor(installment, LocalDate.of(2027, 1, 1)));
        assertEquals(new BigDecimal("525.00"), PremiumCalculator.amountDueOn(installment, LocalDate.of(2027, 1, 1)));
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
        installment.setPaymentStatus(new BigDecimal(paid).signum() > 0 ? PaymentStatus.PARTIALLY_PAID : PaymentStatus.PENDING);
        return installment;
    }
}
