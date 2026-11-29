package com.healthdekho.exception;

/**
 * Thrown when a business rule is broken, e.g. "age not eligible" or
 * "installment already paid". Returns HTTP 400 with the message.
 * Because it is a RuntimeException, any @Transactional method that throws it is rolled back.
 */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
