package com.healthdekho.service;

import com.healthdekho.entity.PremiumFrequency;
import com.healthdekho.entity.PremiumInstallment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;

/**
 * All money and date calculations in ONE place.
 * Plain static methods (no Spring, no database) so they are easy to unit test.
 * Money always uses BigDecimal (never double) to avoid rounding errors.
 */
public final class PremiumCalculator {

    /** Late payment penalty = 10% of the installment premium. */
    public static final BigDecimal PENALTY_RATE = new BigDecimal("0.10");

    /** Grace period after the due date. */
    public static final int GRACE_PERIOD_MONTHS = 1;

    private PremiumCalculator() {
        // utility class - no objects needed
    }

    /** Age in completed years, e.g. born 1990-05-15, today 2026-11-30 -> 36. */
    public static int calculateAge(LocalDate dateOfBirth, LocalDate today) {
        return Period.between(dateOfBirth, today).getYears();
    }

    /** Maturity date = start date + term (e.g. 2026-01-01 + 5 years = 2031-01-01). */
    public static LocalDate calculateMaturityDate(LocalDate startDate, int termYears) {
        return startDate.plusYears(termYears);
    }

    /** Number of installments = installments per year x term (e.g. MONTHLY, 5 years = 60). */
    public static int numberOfInstallments(PremiumFrequency frequency, int termYears) {
        return frequency.installmentsPerYear() * termYears;
    }

    /** Total premium payable = premium x number of installments (e.g. 1200 x 60 = 72000). */
    public static BigDecimal calculateTotalPremium(BigDecimal premiumAmount, PremiumFrequency frequency, int termYears) {
        int installments = numberOfInstallments(frequency, termYears);
        return premiumAmount.multiply(BigDecimal.valueOf(installments)).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Due date of installment number N (N starts at 1).
     * Installment 1 is due on the start date, then every 1/3/6/12 months.
     */
    public static LocalDate calculateDueDate(LocalDate startDate, PremiumFrequency frequency, int installmentNumber) {
        long monthsToAdd = (long) (installmentNumber - 1) * frequency.monthsBetweenInstallments();
        return startDate.plusMonths(monthsToAdd);
    }

    /** Grace period ends one month after the due date. */
    public static LocalDate calculateGracePeriodEnd(LocalDate dueDate) {
        return dueDate.plusMonths(GRACE_PERIOD_MONTHS);
    }

    /** A payment is late if it is made AFTER the grace period end date. */
    public static boolean isLate(LocalDate gracePeriodEndDate, LocalDate paymentDate) {
        return paymentDate.isAfter(gracePeriodEndDate);
    }

    /** Penalty = 10% of the FULL installment premium (e.g. 850 -> 85.00). */
    public static BigDecimal calculateLatePenalty(BigDecimal premiumAmount) {
        return premiumAmount.multiply(PENALTY_RATE).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Penalty that applies if the installment is paid on the given date.
     * - Already charged before? keep that amount (it is charged only once).
     * - Not charged yet and the payment is late? 10% of the premium.
     * - Otherwise: no penalty.
     */
    public static BigDecimal penaltyFor(PremiumInstallment installment, LocalDate paymentDate) {
        if (installment.getPenaltyAmount().signum() > 0) {
            return installment.getPenaltyAmount();
        }
        if (isLate(installment.getGracePeriodEndDate(), paymentDate)) {
            return calculateLatePenalty(installment.getPremiumAmount());
        }
        return BigDecimal.ZERO;
    }

    /** Amount needed to fully pay this installment on the given date (premium + penalty - already paid). */
    public static BigDecimal amountDueOn(PremiumInstallment installment, LocalDate paymentDate) {
        BigDecimal total = installment.getPremiumAmount().add(penaltyFor(installment, paymentDate));
        BigDecimal due = total.subtract(installment.getAmountPaid());
        return due.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
