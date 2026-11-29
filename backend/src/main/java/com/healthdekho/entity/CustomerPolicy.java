package com.healthdekho.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Maps to the "customer_policies" table - a policy registered by a customer.
 * One customer has many policies; one policy has many installments.
 */
@Entity
@Table(name = "customer_policies")
public class CustomerPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "policy_number", nullable = false, unique = true)
    private String policyNumber;

    // Many policies belong to one customer (foreign key customer_id)
    @ManyToOne(optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    // Many policies can use the same product (foreign key product_id)
    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id")
    private InsuranceProduct product;

    @Column(name = "policy_start_date", nullable = false)
    private LocalDate policyStartDate;

    @Column(name = "policy_maturity_date", nullable = false)
    private LocalDate policyMaturityDate;

    @Column(name = "policy_term_years", nullable = false)
    private Integer policyTermYears;

    @Enumerated(EnumType.STRING)
    @Column(name = "premium_frequency", nullable = false)
    private PremiumFrequency premiumFrequency;

    @Column(name = "premium_amount", nullable = false)
    private BigDecimal premiumAmount;

    @Column(name = "sum_insured", nullable = false)
    private BigDecimal sumInsured;

    @Column(name = "total_premium_payable", nullable = false)
    private BigDecimal totalPremiumPayable;

    @Enumerated(EnumType.STRING)
    @Column(name = "policy_status")
    private PolicyStatus policyStatus;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // One policy has many installments. CascadeType.ALL = saving the policy also saves its installments.
    @OneToMany(mappedBy = "policy", cascade = CascadeType.ALL)
    @OrderBy("installmentNumber ASC")
    private List<PremiumInstallment> installments = new ArrayList<>();

    /** Adds an installment and links it back to this policy (keeps both sides in sync). */
    public void addInstallment(PremiumInstallment installment) {
        installment.setPolicy(this);
        installments.add(installment);
    }

    // ----- Getters and setters -----

    public Long getPolicyId() { return policyId; }
    public void setPolicyId(Long policyId) { this.policyId = policyId; }

    public String getPolicyNumber() { return policyNumber; }
    public void setPolicyNumber(String policyNumber) { this.policyNumber = policyNumber; }

    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }

    public InsuranceProduct getProduct() { return product; }
    public void setProduct(InsuranceProduct product) { this.product = product; }

    public LocalDate getPolicyStartDate() { return policyStartDate; }
    public void setPolicyStartDate(LocalDate policyStartDate) { this.policyStartDate = policyStartDate; }

    public LocalDate getPolicyMaturityDate() { return policyMaturityDate; }
    public void setPolicyMaturityDate(LocalDate policyMaturityDate) { this.policyMaturityDate = policyMaturityDate; }

    public Integer getPolicyTermYears() { return policyTermYears; }
    public void setPolicyTermYears(Integer policyTermYears) { this.policyTermYears = policyTermYears; }

    public PremiumFrequency getPremiumFrequency() { return premiumFrequency; }
    public void setPremiumFrequency(PremiumFrequency premiumFrequency) { this.premiumFrequency = premiumFrequency; }

    public BigDecimal getPremiumAmount() { return premiumAmount; }
    public void setPremiumAmount(BigDecimal premiumAmount) { this.premiumAmount = premiumAmount; }

    public BigDecimal getSumInsured() { return sumInsured; }
    public void setSumInsured(BigDecimal sumInsured) { this.sumInsured = sumInsured; }

    public BigDecimal getTotalPremiumPayable() { return totalPremiumPayable; }
    public void setTotalPremiumPayable(BigDecimal totalPremiumPayable) { this.totalPremiumPayable = totalPremiumPayable; }

    public PolicyStatus getPolicyStatus() { return policyStatus; }
    public void setPolicyStatus(PolicyStatus policyStatus) { this.policyStatus = policyStatus; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public List<PremiumInstallment> getInstallments() { return installments; }
}
