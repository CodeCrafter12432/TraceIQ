package com.example.orders;
public record OrderReceipt(String sku, int units, String shippingLabel, int centsPerUnit) {}
