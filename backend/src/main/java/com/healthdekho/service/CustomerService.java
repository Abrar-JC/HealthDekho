package com.healthdekho.service;

import com.healthdekho.dto.CustomerProfileResponse;
import com.healthdekho.entity.Customer;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * Logged-in customer's profile (used to pre-fill the registration form - FR-3 A).
 */
@Service
public class CustomerService {

    private final CurrentUserService currentUserService;

    public CustomerService(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    public CustomerProfileResponse getMyProfile() {
        Customer customer = currentUserService.getCurrentCustomer();
        int age = PremiumCalculator.calculateAge(customer.getDateOfBirth(), LocalDate.now());
        return CustomerProfileResponse.from(customer, age);
    }
}
