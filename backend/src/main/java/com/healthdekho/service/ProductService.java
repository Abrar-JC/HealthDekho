package com.healthdekho.service;

import com.healthdekho.dto.ProductResponse;
import com.healthdekho.entity.Customer;
import com.healthdekho.entity.InsuranceProduct;
import com.healthdekho.exception.ResourceNotFoundException;
import com.healthdekho.repository.CustomerPolicyRepository;
import com.healthdekho.repository.InsuranceProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * FR-1 C: Available insurance products.
 */
@Service
public class ProductService {

    private final InsuranceProductRepository productRepository;
    private final CustomerPolicyRepository policyRepository;
    private final CurrentUserService currentUserService;

    public ProductService(InsuranceProductRepository productRepository,
                          CustomerPolicyRepository policyRepository,
                          CurrentUserService currentUserService) {
        this.productRepository = productRepository;
        this.policyRepository = policyRepository;
        this.currentUserService = currentUserService;
    }

    /** Active products the logged-in customer has NOT registered yet. */
    @Transactional(readOnly = true)
    public List<ProductResponse> getAvailableProducts() {
        Customer customer = currentUserService.getCurrentCustomer();
        return findAvailableProducts(customer).stream()
                .map(ProductResponse::from)
                .toList();
    }

    /** One active product (used by the registration page). */
    @Transactional(readOnly = true)
    public ProductResponse getProduct(Long productId) {
        return ProductResponse.from(getActiveProduct(productId));
    }

    /**
     * Duplicate-registration rule: a customer can own each product only once
     * (database: UNIQUE(customer_id, product_id)). So we hide products they already own.
     * Also used by the AI recommendation feature.
     */
    public List<InsuranceProduct> findAvailableProducts(Customer customer) {
        // Step 1: ids of products this customer already owns (Stream + Collectors.toSet)
        Set<Long> ownedProductIds = policyRepository
                .findByCustomerCustomerIdOrderByPolicyStartDateDesc(customer.getCustomerId())
                .stream()
                .map(policy -> policy.getProduct().getProductId())
                .collect(Collectors.toSet());

        // Step 2: all active products, minus the owned ones
        return productRepository.findByActiveTrueOrderByProductCode().stream()
                .filter(product -> !ownedProductIds.contains(product.getProductId()))
                .toList();
    }

    /** Finds a product by id; it must exist AND be active. Uses Optional for the lookup. */
    public InsuranceProduct getActiveProduct(Long productId) {
        return productRepository.findById(productId)
                .filter(product -> Boolean.TRUE.equals(product.getActive()))
                .orElseThrow(() -> new ResourceNotFoundException("Insurance product not found or not active: " + productId));
    }
}
