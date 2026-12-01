package com.healthdekho.service;

import com.healthdekho.entity.Customer;
import com.healthdekho.exception.ResourceNotFoundException;
import com.healthdekho.repository.CustomerRepository;
import com.healthdekho.security.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Finds the logged-in user. The JwtAuthFilter already put the user's email and role
 * (both read from the token) into the SecurityContext, so we never trust ids sent by the frontend.
 */
@Service
public class CurrentUserService {

    private final CustomerRepository customerRepository;

    public CurrentUserService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    /** True if the logged-in user is the admin. */
    public boolean isAdmin() {
        return getAuthentication().getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + Role.ADMIN));
    }

    /** The logged-in customer's row from the customers table. */
    public Customer getCurrentCustomer() {
        String email = getAuthentication().getName();
        return customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Logged-in customer not found"));
    }

    private Authentication getAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
