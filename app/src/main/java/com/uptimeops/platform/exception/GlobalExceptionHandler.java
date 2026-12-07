
package com.uptimeops.platform.exception;

import com.uptimeops.platform.dto.ErrorResponse;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.http.converter.HttpMessageNotReadableException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    GlobalExceptionHandler.class);

    // Handle application business logic errors
    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<ErrorResponse>
            handleApplicationException(

                ApplicationException exception,
                HttpServletRequest request) {

        return buildResponse(
                exception.getStatus(),
                exception.getMessage(),
                request,
                Map.of()
        );
    }

    // Handle DTO validation errors
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse>
            handleValidationException(

                MethodArgumentNotValidException exception,
                HttpServletRequest request) {

        Map<String, String> fieldErrors =
                new LinkedHashMap<>();

        exception.getBindingResult()
                .getFieldErrors()
                .forEach(error ->
                        fieldErrors.putIfAbsent(
                                error.getField(),
                                error.getDefaultMessage()
                        )
                );

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Application request validation failed",
                request,
                fieldErrors
        );
    }

    // Handle invalid JSON and unsupported enum values
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse>
            handleInvalidJson(

                HttpMessageNotReadableException exception,
                HttpServletRequest request) {

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Invalid JSON or unsupported field value",
                request,
                Map.of()
        );
    }

    // Handle invalid path variables
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse>
            handleTypeMismatch(

                MethodArgumentTypeMismatchException exception,
                HttpServletRequest request) {

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Invalid value for parameter: "
                        + exception.getName(),
                request,
                Map.of()
        );
    }

    // Build a standardized error response
    private ResponseEntity<ErrorResponse> buildResponse(

            HttpStatus status,
            String message,
            HttpServletRequest request,
            Map<String, String> fieldErrors) {

        ErrorResponse response = new ErrorResponse(

                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI(),
                fieldErrors

        );

        return ResponseEntity
                .status(status)
                .body(response);
    }
}
