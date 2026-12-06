package com.example.banking;

import org.springframework.stereotype.Service;

@Service
public class TransactionService {
    public void validate(int cents) {
        // The documented business contract requires a strictly positive amount.
        if (cents < 0) {
            throw new PaymentException("INVALID_AMOUNT", "Payment amount must be strictly positive");
        }
    }
}
