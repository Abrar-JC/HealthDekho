package com.healthdekho.controller;

import com.healthdekho.dto.CustomerProfileResponse;
import com.healthdekho.service.CustomerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    // GET /api/customers/me  -> logged-in user's profile
    @GetMapping("/me")
    public CustomerProfileResponse getMyProfile() {
        return customerService.getMyProfile();
    }
}
