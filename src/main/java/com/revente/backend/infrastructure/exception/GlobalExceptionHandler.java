package com.revente.backend.infrastructure.exception;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.revente.backend.common.ApiError;
import com.revente.backend.infrastructure.exception.custom.EntityNotFoundException;
import com.revente.backend.infrastructure.exception.custom.AuthenticationFailedException;
import com.revente.backend.infrastructure.exception.custom.InsufficientStockException;
import com.revente.backend.infrastructure.exception.custom.UserAlreadyExistsException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationExceptions(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getAllErrors().stream()
                .map(error -> {
                    if (error instanceof FieldError fieldError) {
                        return fieldError.getField() + ": " + error.getDefaultMessage();
                    }
                    return error.getDefaultMessage();
                })
                .collect(Collectors.toList());

        ApiError apiError = new ApiError(
                "VALIDACION_FALLIDA",
                "Error de validación: Verifique los datos enviados",
                details,
                LocalDateTime.now());
        return ResponseEntity.badRequest().body(apiError);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(IllegalArgumentException ex) {
        ApiError apiError = new ApiError(
                "BAD_REQUEST",
                ex.getMessage(), // Mensaje directo de la excepción (ya traducido)
                List.of(ex.getMessage()),
                LocalDateTime.now());
        return ResponseEntity.badRequest().body(apiError);
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleUserAlreadyExists(UserAlreadyExistsException ex) {
        ApiError apiError = new ApiError(
                "USER_EXISTS",
                "El número de celular o DNI ya se encuentra registrado",
                List.of(ex.getMessage()),
                LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(apiError);
    }

    @ExceptionHandler(AuthenticationFailedException.class)
    public ResponseEntity<ApiError> handleAuthenticationFailed(AuthenticationFailedException ex) {
        ApiError apiError = new ApiError(
                "AUTH_ERROR",
                "La sesión ha expirado o el código es inválido",
                List.of(ex.getMessage()),
                LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(apiError);
    }

    @ExceptionHandler(com.revente.backend.infrastructure.exception.custom.ForbiddenException.class)
    public ResponseEntity<ApiError> handleForbidden(
            com.revente.backend.infrastructure.exception.custom.ForbiddenException ex) {
        ApiError apiError = new ApiError("FORBIDDEN", ex.getMessage(), List.of(), LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(apiError);
    }

    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleBadParameter(
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException ex) {
        ApiError apiError = new ApiError("BAD_REQUEST", "Parámetro inválido: " + ex.getName(), List.of(),
                LocalDateTime.now());
        return ResponseEntity.badRequest().body(apiError);
    }

    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleConcurrentUpdate(
            org.springframework.orm.ObjectOptimisticLockingFailureException ex) {
        ApiError apiError = new ApiError("CONFLICT", "Otra persona acaba de reservar esta entrada", List.of(),
                LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(apiError);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ApiError> handleEntityNotFound(EntityNotFoundException ex) {
        ApiError apiError = new ApiError(
                "NOT_FOUND",
                "El recurso solicitado no existe",
                List.of(ex.getMessage()),
                LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(apiError);
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ApiError> handleInsufficientStock(InsufficientStockException ex) {
        ApiError apiError = new ApiError(
                "NO_STOCK",
                "Lo sentimos, las entradas ya no están disponibles",
                List.of(ex.getMessage()),
                LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(apiError);
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoRoute(org.springframework.web.servlet.resource.NoResourceFoundException ex) {
        ApiError apiError = new ApiError("NOT_FOUND", "Ruta no encontrada", List.of(), LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(apiError);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGeneralException(Exception ex) {
        // Log the details server-side; never leak internal messages to API clients
        log.error("Unhandled exception", ex);
        ApiError apiError = new ApiError(
                "INTERNAL_SERVER_ERROR",
                "Ha ocurrido un error inesperado",
                List.of(),
                LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(apiError);
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleJsonError(
            org.springframework.http.converter.HttpMessageNotReadableException ex) {
        ApiError apiError = new ApiError(
                "INVALID_JSON",
                "El formato de la solicitud es inválido (JSON incorrecto)",
                List.of(ex.getMessage()),
                LocalDateTime.now());
        return ResponseEntity.badRequest().body(apiError);
    }
}
