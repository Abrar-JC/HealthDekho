package com.healthdekho.service;

import com.healthdekho.entity.Customer;
import com.healthdekho.exception.ResourceNotFoundException;
import com.healthdekho.repository.CustomerRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Finds the logged-in user. The JwtAuthFilter already put the user's email
 * into the SecurityContext, so we never trust a customer id sent by the frontend.
 */
@Service
public class CurrentUserService {

    private final CustomerRepository customerRepository;

    public CurrentUserService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public Customer getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String email = authentication.getName();
        return customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Logged-in user not found"));
    }
}
