package com.healthdekho.repository;

import com.healthdekho.entity.PremiumPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface PremiumPaymentRepository extends JpaRepository<PremiumPayment, Long> {

    // Total PREMIUM paid for a policy (penalties not included)
    @Query("""
            SELECT COALESCE(SUM(p.premiumPaid), 0)
            FROM PremiumPayment p
            WHERE p.installment.policy.policyId = :policyId
            """)
    BigDecimal sumPremiumPaidByPolicyId(@Param("policyId") Long policyId);

    // Total PENALTY already paid for one installment
    @Query("""
            SELECT COALESCE(SUM(p.penaltyPaid), 0)
            FROM PremiumPayment p
            WHERE p.installment.installmentId = :installmentId
            """)
    BigDecimal sumPenaltyPaidByInstallmentId(@Param("installmentId") Long installmentId);
}
