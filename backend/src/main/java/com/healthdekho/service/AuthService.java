package com.healthdekho.service;

import com.healthdekho.dto.LoginRequest;
import com.healthdekho.dto.LoginResponse;
import com.healthdekho.entity.Customer;
import com.healthdekho.repository.CustomerRepository;
import com.healthdekho.security.JwtService;
import com.healthdekho.security.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * FR-1 A: Login.
 *
 * Rules:
 *  1. Every user has the SAME password: COMMON_PASSWORD from the .env file.
 *     (The database has no password column.)
 *  2. If the email is ADMIN_EMAIL from .env, the user is the ADMIN.
 *  3. Otherwise the email must exist in the customers table -> CUSTOMER.
 * Wrong email or password -> BadCredentialsException -> HTTP 401 (see GlobalExceptionHandler).
 */
@Service
public class AuthService {

    private static final String ADMIN_NAME = "HealthDekho Admin";

    private final CustomerRepository customerRepository;
    private final JwtService jwtService;
    private final String commonPassword;
    private final String adminEmail;

    public AuthService(CustomerRepository customerRepository,
                       JwtService jwtService,
                       @Value("${app.auth.common-password}") String commonPassword,
                       @Value("${app.auth.admin-email}") String adminEmail) {
        // Fail at startup (not at the first login) with a clear message. The value itself is never printed.
        if (!StringUtils.hasText(commonPassword)) {
            throw new IllegalStateException(
                    "The login password is not configured. Set COMMON_PASSWORD (or INSURANCE_ADMIN_PASSWORD).");
        }
        this.customerRepository = customerRepository;
        this.jwtService = jwtService;
        this.commonPassword = commonPassword;
        this.adminEmail = adminEmail.trim().toLowerCase();
    }

    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();

        // 1. Check the password
        if (!isCommonPassword(request.password())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        // 2. Admin
        if (email.equals(adminEmail)) {
            String token = jwtService.generateToken(email, Role.ADMIN);
            return new LoginResponse(token, ADMIN_NAME, email, Role.ADMIN);
        }

        // 3. Customer
        Customer customer = customerRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        String token = jwtService.generateToken(customer.getEmail(), Role.CUSTOMER);
        return new LoginResponse(token, customer.getCustomerName(), customer.getEmail(), Role.CUSTOMER);
    }

    /** MessageDigest.isEqual compares in constant time, so the response time gives no hint about the password. */
    private boolean isCommonPassword(String typedPassword) {
        return MessageDigest.isEqual(
                typedPassword.getBytes(StandardCharsets.UTF_8),
                commonPassword.getBytes(StandardCharsets.UTF_8));
    }
}
