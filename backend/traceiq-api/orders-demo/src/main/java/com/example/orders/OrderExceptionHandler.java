package com.example.orders;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestControllerAdvice
public class OrderExceptionHandler {
    @ExceptionHandler(OrderException.class)
    public ResponseEntity<Map<String, String>> handle(OrderException error) {
        return ResponseEntity.badRequest().body(Map.of("code", error.code(), "message", error.getMessage()));
    }
}
