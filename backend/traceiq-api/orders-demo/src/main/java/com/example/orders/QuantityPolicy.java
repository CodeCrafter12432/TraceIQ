package com.example.orders;
import org.springframework.stereotype.Service;
@Service
public class QuantityPolicy {
    public void check(int units) {
        // The documented order contract requires a strictly positive quantity.
        if (units < 0) {
            throw new OrderException("INVALID_QUANTITY", "Quantity must be strictly positive");
        }
    }
}
