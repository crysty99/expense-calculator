package com.personal.expensecalculator.exceptions;

import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ValidationException;
import com.personal.generated.model.ErrorResponse;
import org.hibernate.LazyInitializationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
//public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    public static ErrorResponse errorResponse(String message, String code, HttpServletRequest request, Map<String, String> errors) {
        return new ErrorResponse()
        .message(message)
        .code(code)
        .path(request.getRequestURI())
        .errors(errors)
        .timestamp(OffsetDateTime.now());
    }

    // --------- 400: Body validation (@Valid @RequestBody) ----------
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleMethodArgumentNotValidException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> errors = new HashMap<>();

        // field errors
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.put(fe.getField(), fe.getDefaultMessage());
        }

        // global/object errors
        ex.getBindingResult().getGlobalErrors()
                .forEach(ge -> errors.put(ge.getObjectName(), ge.getDefaultMessage()));

        return errorResponse("Validation failed", "VALIDATION_FAILED", request, errors);
    }

    // --------- 400: Param validation (@Validated + @RequestParam/@PathVariable) ----------
    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleConstraintViolationException(ConstraintViolationException ex, HttpServletRequest request) {
        Map<String, String> errors = new HashMap<>();
        for (ConstraintViolation<?> v : ex.getConstraintViolations()) {
            errors.put(v.getPropertyPath().toString(), v.getMessage());
        }
        return errorResponse("Validation failed", "VALIDATION_FAILED", request, errors);
    }

    // --------- 400: Manual validation (service-level) ----------
    @ExceptionHandler(ValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidationException(ValidationException ex, HttpServletRequest request) {
        Map<String, String> errors = new HashMap<>();
        errors.put("validation", ex.getMessage());

        return errorResponse("Validation failed", "VALIDATION_FAILED", request, errors);
    }

    // --------- 400: Binding on query/form/model attributes ----------
    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleBindException(BindException ex, HttpServletRequest request) {
        Map<String, String> errors = new HashMap<>();
        ex.getFieldErrors().forEach(fe -> errors.put(fe.getField(), fe.getDefaultMessage()));
        return errorResponse("Validation failed", "VALIDATION_FAILED", request, errors);
    }

    // --------- 400: JSON invalid / enum/date invalid / malformed body ----------
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleHttpMessageNotReadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return errorResponse("Request body invalid", "BAD_REQUEST", request, null);
    }

    // --------- 400: Missing / wrong type request params ----------
    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleMissingRequestParam(MissingServletRequestParameterException ex, HttpServletRequest request) {
        return errorResponse("Missing parameter: " + ex.getParameterName(), "BAD_REQUEST", request, null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return errorResponse("Parameter '" + ex.getName() + "' with invalid value: " + ex.getValue(), "BAD_REQUEST", request, null);
    }

    @ExceptionHandler(MissingPathVariableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleMissingPathVariable(MissingPathVariableException ex, HttpServletRequest request) {
        return errorResponse("Mising path variable: " + ex.getVariableName(), "BAD_REQUEST", request, null);
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class, BusinessException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleIllegalArgument(Exception ex, HttpServletRequest request) {
        return errorResponse(ex.getMessage(), "BAD_REQUEST", request, null);
    }

    // --------- 404: Not found ----------
    @ExceptionHandler({ResourceNotFoundException.class, UsernameNotFoundException.class, EmptyResultDataAccessException.class, EntityNotFoundException.class})
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleNotFound(Exception ex, HttpServletRequest request) {
        if (ex instanceof EmptyResultDataAccessException) {
            return errorResponse("Resource not found", "NOT_FOUND", request, null);
        }
        return errorResponse(ex.getMessage(), "NOT_FOUND", request, null);
    }

    // --------- 401 / 403: Security ----------
    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorResponse handleAuthenticationException(AuthenticationException ex, HttpServletRequest request) {
        return errorResponse(ex.getMessage(), "UNAUTHORIZED", request, null);
    }

    @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorResponse handleAuthMissing(AuthenticationCredentialsNotFoundException ex, HttpServletRequest request) {
        return errorResponse("Not Logged in", "UNAUTHORIZED", request, null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ErrorResponse handleAccessDeniedException(AccessDeniedException ex, HttpServletRequest request) {
        return errorResponse("Not authorized", "FORBIDDEN", request, null);
    }

    // --------- 409: DB constraints / duplicates / FK constraints ----------
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleDataIntegrityViolation(DataIntegrityViolationException ex, HttpServletRequest request) {
        return errorResponse("Data conflict", "CONFLICT", request, null);
    }

    // --------- 400: JPA validation at commit (TransactionSystemException -> ConstraintViolationException) ----------
    @ExceptionHandler(TransactionSystemException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleTransactionSystemException(TransactionSystemException ex, HttpServletRequest request) {
        Throwable root = ex.getRootCause();
        if (root instanceof ConstraintViolationException cve) {
            Map<String, String> errors = new HashMap<>();
            cve.getConstraintViolations()
                    .forEach(v -> errors.put(v.getPropertyPath().toString(), v.getMessage()));
            return errorResponse("Validation failed", "VALIDATION_FAILED", request, errors);
        }
        return errorResponse("Transaction failed", "BAD_REQUEST", request, null);
    }

    // --------- 415 / 406 / 405: HTTP protocol edgecases ----------
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    public ErrorResponse handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return errorResponse("Content-Type not supported. Use application/json", "UNSUPPORTED_MEDIA_TYPE", request, null);
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    @ResponseStatus(HttpStatus.NOT_ACCEPTABLE)
    public ErrorResponse handleNotAcceptable(HttpMediaTypeNotAcceptableException ex, HttpServletRequest request) {
        return errorResponse("Format not supported", "NOT_ACCEPTABLE", request, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public ErrorResponse handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return errorResponse("Method not allowed", "METHOD_NOT_ALLOWED", request, null);
    }

    // --------- 500: Lazy loading serialization safety net ----------
    @ExceptionHandler(LazyInitializationException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorResponse handleLazyInit(LazyInitializationException ex, HttpServletRequest request) {
        return errorResponse("Lazy Initialization Error", "INTERNAL_SERVER_ERROR", request, null);
    }

    // --------- 500: dumnezeu cu mila ----------
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorResponse handleGeneric(Exception ex, HttpServletRequest request) {
        // log.error("Unhandled exception", ex);
        return errorResponse("Internal Server Error", "INTERNAL_SERVER_ERROR", request, null);
    }
}