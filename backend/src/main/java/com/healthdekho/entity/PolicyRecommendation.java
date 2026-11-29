package com.healthdekho.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Maps to the "policy_recommendations" table - one AI-recommended product for a customer.
 */
@Entity
@Table(name = "policy_recommendations")
public class PolicyRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "recommendation_id")
    private Long recommendationId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id")
    private InsuranceProduct product;

    @Column(name = "customer_goal")
    private String customerGoal;

    @Column(name = "customer_age", nullable = false)
    private Integer customerAge;

    @Column(name = "recommendation_reason", nullable = false)
    private String recommendationReason;

    @Column(name = "suitability_description")
    private String suitabilityDescription;

    @Column(name = "ai_model")
    private String aiModel;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // ----- Getters and setters -----

    public Long getRecommendationId() { return recommendationId; }

    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }

    public InsuranceProduct getProduct() { return product; }
    public void setProduct(InsuranceProduct product) { this.product = product; }

    public String getCustomerGoal() { return customerGoal; }
    public void setCustomerGoal(String customerGoal) { this.customerGoal = customerGoal; }

    public Integer getCustomerAge() { return customerAge; }
    public void setCustomerAge(Integer customerAge) { this.customerAge = customerAge; }

    public String getRecommendationReason() { return recommendationReason; }
    public void setRecommendationReason(String recommendationReason) { this.recommendationReason = recommendationReason; }

    public String getSuitabilityDescription() { return suitabilityDescription; }
    public void setSuitabilityDescription(String suitabilityDescription) { this.suitabilityDescription = suitabilityDescription; }

    public String getAiModel() { return aiModel; }
    public void setAiModel(String aiModel) { this.aiModel = aiModel; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
