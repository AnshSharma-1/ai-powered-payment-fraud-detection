
package com.ansh.fraud_detection.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.annotation.ResponseStatus;
import java.util.NoSuchElementException;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    
        @ExceptionHandler(MethodArgumentNotValidException.class)
        @ResponseStatus(HttpStatus.BAD_REQUEST)
        public List<String> handleValidationErrors(
                MethodArgumentNotValidException ex) {

                return ex.getBindingResult()
                        .getFieldErrors()
                        .stream()
                        .map(error -> error.getDefaultMessage())
                        .toList();
        }
        @ExceptionHandler(IllegalArgumentException.class)
        @ResponseStatus(HttpStatus.CONFLICT)
        public String handleIllegalArgument(IllegalArgumentException ex) {
                return ex.getMessage();
        }
        @ExceptionHandler(IllegalStateException.class)
        public ResponseEntity<String> handleIllegalState(IllegalStateException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(ex.getMessage());
        }
        @ExceptionHandler(AuthorizationDeniedException.class)
        @ResponseStatus(HttpStatus.FORBIDDEN)
        public String handleAuthorizationDenied(
                AuthorizationDeniedException ex) {
                return "Access denied: insufficient permissions";
        }
        @ExceptionHandler(AccessDeniedException.class)
        @ResponseStatus(HttpStatus.FORBIDDEN)
        public String handleAccessDenied(AccessDeniedException ex) {
                return "Access denied: insufficient permissions";
        }
        @ExceptionHandler(NoSuchElementException.class)
        @ResponseStatus(HttpStatus.NOT_FOUND)
        public String handleNotFound(NoSuchElementException ex) {
                return ex.getMessage();
        }
}
