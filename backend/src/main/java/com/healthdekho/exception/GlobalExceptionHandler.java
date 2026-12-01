package com.healthdekho.exception;

import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Catches exceptions from ALL controllers and turns them into a clean JSON
 * error with the right HTTP status code. Controllers stay free of try/catch.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 404 - not found
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    // 400 - business rule broken
    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ErrorResponse> handleBusinessRule(BusinessRuleException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    // 400 - Bean Validation failed (@NotNull, @NotBlank, ...) on a request body
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (ObjectError error : ex.getBindingResult().getAllErrors()) {
            // Java pattern matching with instanceof: check the type AND cast in one step
            if (error instanceof FieldError fieldError) {
                errors.put(fieldError.getField(), fieldError.getDefaultMessage());
            } else {
                errors.put(error.getObjectName(), error.getDefaultMessage());
            }
        }
        ErrorResponse body = new ErrorResponse(LocalDateTime.now(), 400, "Please correct the highlighted fields.", errors);
        return ResponseEntity.badRequest().body(body);
    }

    // 400 - bad JSON or wrong data type in the body (e.g. "abc" for a date)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        return build(HttpStatus.BAD_REQUEST, "The request is not valid. Please check the values you entered.");
    }

    // 400 - wrong type or missing query parameter (e.g. ?productId=abc)
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorResponse> handleBadParameter(Exception ex) {
        return build(HttpStatus.BAD_REQUEST, "A request parameter is missing or has the wrong format.");
    }

    // 401 - wrong email or password at login
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex) {
        return build(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
    }

    // 409 - customer already has this product (checked in PolicyService)
    @ExceptionHandler(DuplicatePolicyException.class)
    public ResponseEntity<ErrorResponse> handleDuplicatePolicy(DuplicatePolicyException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage());
    }

    /**
     * A database rule was broken while saving. We look at WHICH rule:
     *  - uk_customer_product      -> 409, duplicate registration (two registrations at the same moment)
     *  - any other UNIQUE rule    -> 409, the record already exists
     *  - anything else            -> 400, the data is not valid for the database
     * Only the constraint name / SQL state is logged, never the data values.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        ConstraintViolationException violation = findConstraintViolation(ex);
        String constraint = (violation != null && violation.getConstraintName() != null)
                ? violation.getConstraintName().toLowerCase() : "";
        String sqlState = (violation != null) ? violation.getSQLState() : null;
        log.warn("Database constraint violation: constraint={}, sqlState={}", constraint, sqlState);

        if (constraint.equals(DUPLICATE_POLICY_CONSTRAINT)) {
            return build(HttpStatus.CONFLICT, "You have already registered for this policy.");
        }
        if (UNIQUE_VIOLATION_SQL_STATE.equals(sqlState)) {
            return build(HttpStatus.CONFLICT, "This record already exists.");
        }
        return build(HttpStatus.BAD_REQUEST, "The data could not be saved because it breaks a database rule.");
    }

    private static final String DUPLICATE_POLICY_CONSTRAINT = "uk_customer_product";
    private static final String UNIQUE_VIOLATION_SQL_STATE = "23505"; // PostgreSQL code for unique_violation

    /** Walks the exception causes to find Hibernate's ConstraintViolationException (it knows the constraint name). */
    private ConstraintViolationException findConstraintViolation(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return violation;
            }
        }
        return null;
    }

    // 503 - database is down or unreachable
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleDatabase(DataAccessException ex) {
        log.error("Database error", ex);
        return build(HttpStatus.SERVICE_UNAVAILABLE, "The database is currently unavailable. Please try again later.");
    }

    // 503 - AI model failed
    @ExceptionHandler(AiServiceException.class)
    public ResponseEntity<ErrorResponse> handleAi(AiServiceException ex) {
        log.error("AI service error", ex);
        return build(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    // 500 - anything we did not expect
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleOther(Exception ex) {
        log.error("Unexpected error", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again.");
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ErrorResponse.of(status.value(), message));
    }
}
