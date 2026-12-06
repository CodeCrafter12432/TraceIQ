package com.example.banking;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping
    public PaymentReceipt pay(@RequestBody PaymentRequest request) {
        return payments.pay(request);
    }

    @GetMapping("/accounts/{reference}")
    public Account account(@PathVariable String reference) {
        return payments.account(reference);
    }
}
