package com.example.banking;

public record PaymentReceipt(String account, int acceptedCents, String tier) {}
