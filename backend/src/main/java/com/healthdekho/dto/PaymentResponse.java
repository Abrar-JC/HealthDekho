package com.healthdekho.dto;

import java.util.List;

/** Returned after a payment: the receipts + the updated policy so the screen can refresh. */
public record PaymentResponse(
        String message,
        List<PaymentReceipt> receipts,
        PolicyDetailsResponse policy
) {
}
