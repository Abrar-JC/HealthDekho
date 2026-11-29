package com.healthdekho.controller;

import com.healthdekho.dto.*;
import com.healthdekho.service.PolicyService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Policies: dashboard (FR-1 B), registration (FR-3), details (FR-4 A/B), search (FR-5). */
@RestController
@RequestMapping("/api/policies")
public class PolicyController {

    private final PolicyService policyService;

    public PolicyController(PolicyService policyService) {
        this.policyService = policyService;
    }

    // GET /api/policies/my -> logged-in customer's policies
    @GetMapping("/my")
    public List<PolicyResponse> getMyPolicies() {
        return policyService.getMyPolicies();
    }

    // GET /api/policies/preview?productId=1&startDate=2026-12-01 -> calculated values for the form
    @GetMapping("/preview")
    public PolicyPreviewResponse previewPolicy(
            @RequestParam Long productId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate) {
        return policyService.previewPolicy(productId, startDate);
    }

    // POST /api/policies -> register a new policy (returns HTTP 201 Created)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PolicyRegistrationResponse registerPolicy(@Valid @RequestBody PolicyRegistrationRequest request) {
        return policyService.registerPolicy(request);
    }

    // GET /api/policies/search?policyNumber=...&customerName=...&dateOfBirth=...&page=0&size=10
    @GetMapping("/search")
    public PageResponse<PolicySearchResult> searchPolicies(
            @RequestParam(required = false) String policyNumber,
            @RequestParam(required = false) String customerName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateOfBirth,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return policyService.searchPolicies(policyNumber, customerName, dateOfBirth, page, size);
    }

    // GET /api/policies/HDK-2026-1001 -> summary + installment schedule
    // (declared after /my, /preview and /search; Spring picks the exact paths first)
    @GetMapping("/{policyNumber}")
    public PolicyDetailsResponse getPolicyDetails(@PathVariable String policyNumber) {
        return policyService.getPolicyDetails(policyNumber);
    }
}
