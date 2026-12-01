package com.healthdekho.dto;

import java.util.List;

/**
 * Returned after a payment: the receipts + the updated policy so the screen can refresh.
 * alreadyProcessed = true when the same payment request was sent again and nothing new was charged.
 */
public record PaymentResponse(
        String message,
        boolean alreadyProcessed,
        List<PaymentReceipt> receipts,
        PolicyDetailsResponse policy
) {
}
