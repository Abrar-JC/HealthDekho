package com.healthdekho.repository;

import com.healthdekho.entity.PolicyRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyRecommendationRepository extends JpaRepository<PolicyRecommendation, Long> {
}
