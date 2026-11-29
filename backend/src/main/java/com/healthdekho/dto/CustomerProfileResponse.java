package com.healthdekho.dto;

import com.healthdekho.entity.Customer;

import java.time.LocalDate;

/** Logged-in customer's details (used to pre-fill the registration form). */
public record CustomerProfileResponse(
        Long customerId,
        String customerName,
        LocalDate dateOfBirth,
        int age,
        String email,
        String phoneNumber,
        String address,
        String role
) {
    public static CustomerProfileResponse from(Customer customer, int age) {
        return new CustomerProfileResponse(
                customer.getCustomerId(),
                customer.getCustomerName(),
                customer.getDateOfBirth(),
                age,
                customer.getEmail(),
                customer.getPhoneNumber(),
                customer.getAddress(),
                customer.getRole());
    }
}
