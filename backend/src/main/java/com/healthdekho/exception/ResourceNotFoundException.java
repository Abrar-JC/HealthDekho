package com.healthdekho.exception;

/** Thrown when something does not exist (or the user may not see it). Returns HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
