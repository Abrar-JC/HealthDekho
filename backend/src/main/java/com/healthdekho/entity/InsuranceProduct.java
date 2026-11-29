package com.healthdekho.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

/**
 * Maps to the "insurance_products" table - the master catalog of products.
 */
@Entity
@Table(name = "insurance_products")
public class InsuranceProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "product_id")
    private Long productId;

    @Column(name = "product_code", nullable = false, unique = true)
    private String productCode;

    @Column(name = "policy_name", nullable = false)
    private String policyName;

    @Column(name = "policy_type", nullable = false)
    private String policyType;

    @Column(name = "policy_term_years", nullable = false)
    private Integer policyTermYears;

    @Column(name = "sum_insured", nullable = false)
    private BigDecimal sumInsured;

    @Enumerated(EnumType.STRING)
    @Column(name = "premium_frequency", nullable = false)
    private PremiumFrequency premiumFrequency;

    @Column(name = "premium_amount", nullable = false)
    private BigDecimal premiumAmount;

    @Column(name = "min_entry_age")
    private Integer minEntryAge;

    @Column(name = "max_entry_age")
    private Integer maxEntryAge;

    @Column(name = "active")
    private Boolean active;

    // ----- Getters and setters -----

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }

    public String getPolicyName() { return policyName; }
    public void setPolicyName(String policyName) { this.policyName = policyName; }

    public String getPolicyType() { return policyType; }
    public void setPolicyType(String policyType) { this.policyType = policyType; }

    public Integer getPolicyTermYears() { return policyTermYears; }
    public void setPolicyTermYears(Integer policyTermYears) { this.policyTermYears = policyTermYears; }

    public BigDecimal getSumInsured() { return sumInsured; }
    public void setSumInsured(BigDecimal sumInsured) { this.sumInsured = sumInsured; }

    public PremiumFrequency getPremiumFrequency() { return premiumFrequency; }
    public void setPremiumFrequency(PremiumFrequency premiumFrequency) { this.premiumFrequency = premiumFrequency; }

    public BigDecimal getPremiumAmount() { return premiumAmount; }
    public void setPremiumAmount(BigDecimal premiumAmount) { this.premiumAmount = premiumAmount; }

    public Integer getMinEntryAge() { return minEntryAge; }
    public void setMinEntryAge(Integer minEntryAge) { this.minEntryAge = minEntryAge; }

    public Integer getMaxEntryAge() { return maxEntryAge; }
    public void setMaxEntryAge(Integer maxEntryAge) { this.maxEntryAge = maxEntryAge; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
