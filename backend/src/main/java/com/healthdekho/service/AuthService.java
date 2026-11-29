package com.healthdekho.service;

import com.healthdekho.dto.LoginRequest;
import com.healthdekho.dto.LoginResponse;
import com.healthdekho.entity.Customer;
import com.healthdekho.exception.ResourceNotFoundException;
import com.healthdekho.repository.CustomerRepository;
import com.healthdekho.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

/**
 * FR-1 A: Customer authentication.
 */
@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final CustomerRepository customerRepository;
    private final JwtService jwtService;

    public AuthService(AuthenticationManager authenticationManager,
                       CustomerRepository customerRepository,
                       JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.customerRepository = customerRepository;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();

        // Spring Security checks the password against the BCrypt hash.
        // Wrong email or password -> BadCredentialsException -> HTTP 401 (see GlobalExceptionHandler).
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));

        Customer customer = customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String token = jwtService.generateToken(customer.getEmail(), customer.getRole());
        return new LoginResponse(token, customer.getCustomerName(), customer.getEmail(), customer.getRole());
    }
}
