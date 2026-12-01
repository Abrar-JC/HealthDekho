package com.healthdekho.controller;

import com.healthdekho.dto.PaymentHistoryResponse;
import com.healthdekho.dto.PaymentRequest;
import com.healthdekho.dto.PaymentResponse;
import com.healthdekho.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** FR-4 C: Premium payments and payment history. */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // POST /api/payments  body: { policyNumber, installmentIds: [..], amount (optional), paymentMethod, idempotencyKey }
    @PostMapping
    public PaymentResponse makePayment(@Valid @RequestBody PaymentRequest request) {
        return paymentService.makePayment(request);
    }

    // GET /api/payments?policyNumber=HDK-2026-1001 -> payment history of the policy, newest first
    @GetMapping
    public List<PaymentHistoryResponse> getPaymentHistory(@RequestParam String policyNumber) {
        return paymentService.getPaymentHistory(policyNumber);
    }
}
