package com.healthdekho.exception;

/**
 * Thrown when a customer tries to register a product they already have
 * (database rule UNIQUE(customer_id, product_id)). Returns HTTP 409 Conflict.
 */
public class DuplicatePolicyException extends RuntimeException {
    public DuplicatePolicyException(String message) {
        super(message);
    }
}
