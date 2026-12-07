package com.example.orders;
import org.springframework.stereotype.Service;
@Service
public class PricingService {
    private final ProductRepository products;
    public PricingService(ProductRepository products) { this.products = products; }
    public int unitPrice(String sku, int units) {
        var product = products.find(sku).orElseThrow(() ->
                new OrderException("UNKNOWN_SKU", "The product is unavailable"));
        return split(product.centsPerCarton(), units);
    }
    int split(int cents, int units) {
        return cents / units;
    }
}
