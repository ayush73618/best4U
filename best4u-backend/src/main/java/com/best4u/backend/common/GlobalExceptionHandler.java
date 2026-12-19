package com.best4u.backend.common;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static ResponseEntity<Best4UResponse<?>> respond(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Best4UResponse.error(message));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Best4UResponse<?>> handleApiException(ApiException ex) {
        return ResponseEntity.status(ex.getStatus()).body(Best4UResponse.error(ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Best4UResponse<?>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .orElse("Validation failed.");
        return respond(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Best4UResponse<?>> handleConstraint(ConstraintViolationException ex) {
        return respond(HttpStatus.BAD_REQUEST, "Invalid input.");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestPartException.class,
            MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Best4UResponse<?>> handleBadRequest(Exception ex) {
        return respond(HttpStatus.BAD_REQUEST, "The request is malformed or missing required data.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Best4UResponse<?>> handleMethod(HttpRequestMethodNotSupportedException ex) {
        return respond(HttpStatus.METHOD_NOT_ALLOWED, "This action isn't supported here.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Best4UResponse<?>> handleNotFound(NoResourceFoundException ex) {
        return respond(HttpStatus.NOT_FOUND, "Not found.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Best4UResponse<?>> handleDenied(AccessDeniedException ex) {
        return respond(HttpStatus.FORBIDDEN, "You don't have permission to do that.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Best4UResponse<?>> handleIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation", ex);
        return respond(HttpStatus.CONFLICT, "That conflicts with existing data.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Best4UResponse<?>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return respond(HttpStatus.PAYLOAD_TOO_LARGE, "This file is larger than the allowed upload limit.");
    }

    // Unexpected: log the real detail server-side, return a generic message.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Best4UResponse<?>> handleGeneric(Exception ex) {
        log.error("Unhandled exception", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on our end. Please try again.");
    }
}
