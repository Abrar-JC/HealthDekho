package com.healthdekho.exception;

/** Thrown when the AI model (Amazon Bedrock) fails or is unreachable. Returns HTTP 503. */
public class AiServiceException extends RuntimeException {
    public AiServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
