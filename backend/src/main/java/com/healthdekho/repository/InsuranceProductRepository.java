package com.healthdekho.repository;

import com.healthdekho.entity.InsuranceProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InsuranceProductRepository extends JpaRepository<InsuranceProduct, Long> {

    // SELECT * FROM insurance_products WHERE active = true ORDER BY product_code
    List<InsuranceProduct> findByActiveTrueOrderByProductCode();
}
