package com.ecommerce.inventory.controller;

import com.ecommerce.inventory.dto.InsufficientStockException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class InsufficientStockHandler {

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<Map<String, Object>> handle(InsufficientStockException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "error", ex.getErrorCode(),
                "message", ex.getMessage(),
                "unavailableItems", ex.getUnavailableItems(),
                "path", req.getRequestURI()));
    }
}
