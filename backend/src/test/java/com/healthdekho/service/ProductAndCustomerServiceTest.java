package com.healthdekho.service;

import com.healthdekho.dto.CustomerProfileResponse;
import com.healthdekho.dto.ProductResponse;
import com.healthdekho.entity.Customer;
import com.healthdekho.entity.CustomerPolicy;
import com.healthdekho.entity.InsuranceProduct;
import com.healthdekho.entity.PremiumFrequency;
import com.healthdekho.exception.ResourceNotFoundException;
import com.healthdekho.repository.CustomerPolicyRepository;
import com.healthdekho.repository.CustomerRepository;
import com.healthdekho.repository.InsuranceProductRepository;
import com.healthdekho.security.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the smaller services:
 *   ProductService      - FR-1 C available products (owned products are hidden)
 *   CustomerService     - profile with calculated age
 *   CurrentUserService  - reads the logged-in user from the security context
 */
@ExtendWith(MockitoExtension.class)
class ProductAndCustomerServiceTest {

    @Mock
    private InsuranceProductRepository productRepository;
    @Mock
    private CustomerPolicyRepository policyRepository;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private CurrentUserService mockedCurrentUser;

    private final LocalDate today = LocalDate.now();
    private Customer rahul;
    private InsuranceProduct health;
    private InsuranceProduct life;

    @BeforeEach
    void setUp() {
        rahul = TestData.customer(1L, "Rahul Sharma", today.minusYears(36), "rahul@gmail.com");
        health = TestData.product(10L, "HEALTH001", 5, PremiumFrequency.MONTHLY, "1200", 18, 65);
        life = TestData.product(20L, "LIFE001", 10, PremiumFrequency.MONTHLY, "850", 18, 60);
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    // ---------------- ProductService ----------------

    @Test
    void availableProductsHideProductsTheCustomerAlreadyOwns() {
        ProductService productService = new ProductService(productRepository, policyRepository, mockedCurrentUser);
        CustomerPolicy ownedHealthPolicy = TestData.policy(100L, "HDK-2026-1001", rahul, health, today, 1);
        when(mockedCurrentUser.getCurrentCustomer()).thenReturn(rahul);
        when(policyRepository.findByCustomerCustomerIdOrderByPolicyStartDateDesc(1L)).thenReturn(List.of(ownedHealthPolicy));
        when(productRepository.findByActiveTrueOrderByProductCode()).thenReturn(List.of(health, life));

        List<ProductResponse> products = productService.getAvailableProducts();

        assertThat(products).extracting(ProductResponse::productCode).containsExactly("LIFE001");
    }

    @Test
    void getProductReturnsAnActiveProduct() {
        ProductService productService = new ProductService(productRepository, policyRepository, mockedCurrentUser);
        when(productRepository.findById(10L)).thenReturn(Optional.of(health));

        assertThat(productService.getProduct(10L).policyName()).isEqualTo("HEALTH001 Plan");
    }

    @Test
    void inactiveOrMissingProductGivesNotFound() {
        ProductService productService = new ProductService(productRepository, policyRepository, mockedCurrentUser);
        health.setActive(false);
        when(productRepository.findById(10L)).thenReturn(Optional.of(health));
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getActiveProduct(10L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> productService.getActiveProduct(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------------- CustomerService ----------------

    @Test
    void profileContainsCalculatedAge() {
        CustomerService customerService = new CustomerService(mockedCurrentUser);
        when(mockedCurrentUser.getCurrentCustomer()).thenReturn(rahul);

        CustomerProfileResponse profile = customerService.getMyProfile();

        assertThat(profile.age()).isEqualTo(36);
        assertThat(profile.email()).isEqualTo("rahul@gmail.com");
    }

    // ---------------- CurrentUserService ----------------

    private void loginAs(String email, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                email, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    @Test
    void currentUserIsAdminOnlyWithAdminRole() {
        CurrentUserService currentUserService = new CurrentUserService(customerRepository);

        loginAs("admin@healthdekho.com", Role.ADMIN);
        assertThat(currentUserService.isAdmin()).isTrue();

        loginAs("rahul@gmail.com", Role.CUSTOMER);
        assertThat(currentUserService.isAdmin()).isFalse();
    }

    @Test
    void currentCustomerIsFoundByTheEmailInTheToken() {
        CurrentUserService currentUserService = new CurrentUserService(customerRepository);
        when(customerRepository.findByEmail("rahul@gmail.com")).thenReturn(Optional.of(rahul));
        loginAs("rahul@gmail.com", Role.CUSTOMER);

        assertThat(currentUserService.getCurrentCustomer()).isEqualTo(rahul);
    }

    @Test
    void unknownLoggedInCustomerGivesNotFound() {
        CurrentUserService currentUserService = new CurrentUserService(customerRepository);
        when(customerRepository.findByEmail("ghost@gmail.com")).thenReturn(Optional.empty());
        loginAs("ghost@gmail.com", Role.CUSTOMER);

        assertThatThrownBy(currentUserService::getCurrentCustomer).isInstanceOf(ResourceNotFoundException.class);
    }
}
