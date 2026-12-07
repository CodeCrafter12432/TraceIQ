package com.example.orders;
public class OrderException extends RuntimeException {
    private final String code;
    public OrderException(String code, String message) {
        super(message);
        this.code = code;
    }
    public String code() { return code; }
}
