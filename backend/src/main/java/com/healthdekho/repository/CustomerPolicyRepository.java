package com.healthdekho.repository;

import com.healthdekho.entity.CustomerPolicy;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerPolicyRepository extends JpaRepository<CustomerPolicy, Long> {

    // All policies of one customer (dashboard)
    List<CustomerPolicy> findByCustomerCustomerIdOrderByPolicyStartDateDesc(Long customerId);

    // Duplicate-registration rule: does this customer already have this product?
    boolean existsByCustomerCustomerIdAndProductProductId(Long customerId, Long productId);

    boolean existsByPolicyNumber(String policyNumber);

    // Single-record lookup by policy number (case-insensitive)
    Optional<CustomerPolicy> findByPolicyNumberIgnoreCase(String policyNumber);

    /**
     * Same lookup, but locks the policy row (SELECT ... FOR UPDATE) until the
     * transaction ends. Used for payments, so two payments on the same policy
     * cannot run at the same time and pay one installment twice.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM CustomerPolicy p WHERE UPPER(p.policyNumber) = UPPER(:policyNumber)")
    Optional<CustomerPolicy> findForUpdate(@Param("policyNumber") String policyNumber);

    // Search by customer name (admin: all customers), one page at a time
    Page<CustomerPolicy> findByCustomerCustomerNameContainingIgnoreCase(String customerName, Pageable pageable);

    // Search by customer name, but only inside one customer's own policies
    Page<CustomerPolicy> findByCustomerCustomerIdAndCustomerCustomerNameContainingIgnoreCase(
            Long customerId, String customerName, Pageable pageable);
}
