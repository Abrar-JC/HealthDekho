package com.healthdekho.service;

import com.healthdekho.entity.PaymentStatus;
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

    /** Late payment penalty = 10% of the OUTSTANDING premium of the installment. */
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

    /**
     * Maturity date = start date + term - 1 day (inclusive convention: the start day counts as day 1).
     * e.g. 2026-11-20 + 20 years = 2046-11-20, minus 1 day = 2046-11-19.
     * Leap years: Java clamps Feb 29 to Feb 28 in non-leap years, e.g. 2026-03-01 + 2 years - 1 day = 2028-02-29.
     */
    public static LocalDate calculateMaturityDate(LocalDate startDate, int termYears) {
        return startDate.plusYears(termYears).minusDays(1);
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

    /** Penalty = 10% of the outstanding premium (e.g. 750 still unpaid -> 75.00). */
    public static BigDecimal calculateLatePenalty(BigDecimal outstandingPremium) {
        return outstandingPremium.multiply(PENALTY_RATE).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Premium of this installment that is still unpaid, penalties NOT included.
     * Used only BEFORE a penalty is charged: until then, everything paid was premium.
     * e.g. premium 1250, paid 500 -> 750
     */
    public static BigDecimal outstandingPremiumBeforePenalty(PremiumInstallment installment) {
        return installment.getPremiumAmount().subtract(installment.getAmountPaid()).max(BigDecimal.ZERO);
    }

    /**
     * Penalty that applies if the installment is paid on the given date.
     * - Already charged before? keep that amount (it is charged only once).
     * - Fully paid? never a new penalty.
     * - Not charged yet and the payment is late? 10% of the OUTSTANDING premium.
     *     e.g. premium 1250, 500 paid on time, rest paid late -> 10% of 750 = 75
     * - Otherwise: no penalty.
     */
    public static BigDecimal penaltyFor(PremiumInstallment installment, LocalDate paymentDate) {
        if (installment.getPenaltyAmount().signum() > 0) {
            return installment.getPenaltyAmount();
        }
        if (installment.getPaymentStatus() == PaymentStatus.PAID) {
            return BigDecimal.ZERO;
        }
        if (isLate(installment.getGracePeriodEndDate(), paymentDate)) {
            return calculateLatePenalty(outstandingPremiumBeforePenalty(installment));
        }
        return BigDecimal.ZERO;
    }

    /**
     * Amount needed to fully pay this installment on the given date (premium + penalty - already paid).
     * e.g. 1250 + 75 - 500 = 825
     */
    public static BigDecimal amountDueOn(PremiumInstallment installment, LocalDate paymentDate) {
        BigDecimal total = installment.getPremiumAmount().add(penaltyFor(installment, paymentDate));
        BigDecimal due = total.subtract(installment.getAmountPaid());
        return due.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
