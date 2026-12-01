package com.healthdekho.service;

import com.healthdekho.dto.LoginRequest;
import com.healthdekho.dto.LoginResponse;
import com.healthdekho.entity.Customer;
import com.healthdekho.repository.CustomerRepository;
import com.healthdekho.security.JwtService;
import com.healthdekho.security.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Unit tests for AuthService (FR-1 A): one common password for everybody,
 * ADMIN_EMAIL logs in as admin, every other email must be a customer.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String COMMON_PASSWORD = "test-password";

    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(customerRepository, jwtService, COMMON_PASSWORD, " Admin@HealthDekho.com ");
    }

    @Test
    void adminEmailLogsInAsAdmin() {
        when(jwtService.generateToken("admin@healthdekho.com", Role.ADMIN)).thenReturn("admin-token");

        LoginResponse response = authService.login(new LoginRequest("ADMIN@healthdekho.com", COMMON_PASSWORD));

        assertThat(response.role()).isEqualTo(Role.ADMIN);
        assertThat(response.token()).isEqualTo("admin-token");
        verifyNoInteractions(customerRepository);   // the admin is not stored in the customers table
    }

    @Test
    void customerLogsInWithTheCommonPassword() {
        Customer rahul = TestData.customer(1L, "Rahul Sharma", LocalDate.of(1990, 5, 15), "rahul@gmail.com");
        when(customerRepository.findByEmail("rahul@gmail.com")).thenReturn(Optional.of(rahul));
        when(jwtService.generateToken("rahul@gmail.com", Role.CUSTOMER)).thenReturn("customer-token");

        LoginResponse response = authService.login(new LoginRequest("  Rahul@Gmail.com ", COMMON_PASSWORD));

        assertThat(response.role()).isEqualTo(Role.CUSTOMER);
        assertThat(response.name()).isEqualTo("Rahul Sharma");
        assertThat(response.token()).isEqualTo("customer-token");
    }

    @Test
    void wrongPasswordIsRejected() {
        assertThatThrownBy(() -> authService.login(new LoginRequest("rahul@gmail.com", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(jwtService);
    }

    @Test
    void unknownEmailIsRejected() {
        when(customerRepository.findByEmail("nobody@gmail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@gmail.com", COMMON_PASSWORD)))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(jwtService);
    }

    @Test
    void missingCommonPasswordStopsStartup() {
        assertThatThrownBy(() -> new AuthService(customerRepository, jwtService, " ", "admin@healthdekho.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("COMMON_PASSWORD");
    }
}
