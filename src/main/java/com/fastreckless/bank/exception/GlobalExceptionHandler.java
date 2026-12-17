package com.fastreckless.bank.exception;

import com.fastreckless.bank.dto.ErrorResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DuplicateAccountNameException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateName(
            DuplicateAccountNameException exception
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of("DUPLICATE_ACCOUNT_NAME", exception.getMessage()));
    }

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(
            AccountNotFoundException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of(
                        "ACCOUNT_NOT_FOUND",
                        "Account does not exist"
                ));
    }

    @ExceptionHandler(InsufficientFundsException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientFunds(
            InsufficientFundsException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(
                        "INSUFFICIENT_FUNDS",
                        "Account has insufficient funds"
                ));
    }

    @ExceptionHandler(BalanceOverflowException.class)
    public ResponseEntity<ErrorResponse> handleOverflow(
            BalanceOverflowException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(
                        "BALANCE_OVERFLOW",
                        "Maximum account balance exceeded"
                ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleInvalidArgument(
            IllegalArgumentException exception
    ) {
        return ResponseEntity
                .badRequest()
                .body(ErrorResponse.of(
                        "INVALID_ARGUMENT",
                        exception.getMessage()
                ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException exception
    ) {
        Map<String, String> details = new HashMap<>();

        exception.getBindingResult()
                .getFieldErrors()
                .forEach(error -> details.putIfAbsent(
                        error.getField(),
                        error.getDefaultMessage()
                ));

        ErrorResponse response = new ErrorResponse(
                "VALIDATION_ERROR",
                "Request validation failed",
                Instant.now(),
                details
        );

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleMalformedJson(
            HttpMessageNotReadableException exception
    ) {
        return ResponseEntity
                .badRequest()
                .body(ErrorResponse.of(
                        "INVALID_REQUEST_BODY",
                        "Request body is missing or invalid"
                ));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingHeader(
            MissingRequestHeaderException exception
    ) {
        String header = exception.getHeaderName();
        String message = "Idempotency-Key".equalsIgnoreCase(header)
                ? "Provide a UUID in the Idempotency-Key header."
                : "Missing required header: " + header;
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("MISSING_REQUIRED_HEADER", message));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception
    ) {
        return ResponseEntity
                .badRequest()
                .body(ErrorResponse.of(
                        "INVALID_PARAMETER",
                        "Invalid parameter: " + exception.getName()
                ));
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<ErrorResponse> handleIdempotencyConflict(
            IdempotencyConflictException exception
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(
                        "IDEMPOTENCY_CONFLICT",
                        exception.getMessage(),
                        Instant.now(),
                        Map.of()
                ));
    }

    @ExceptionHandler(IdempotencyCapacityException.class)
    public ResponseEntity<ErrorResponse> handleIdempotencyCapacity(
            IdempotencyCapacityException exception
    ) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponse(
                        "IDEMPOTENCY_CAPACITY_EXCEEDED",
                        exception.getMessage(),
                        Instant.now(),
                        Map.of()
                ));
    }
}