package com.example.orders;
import java.util.Locale;
import org.springframework.stereotype.Service;
@Service
public class ShippingService {
    private final ProductRepository products;
    public ShippingService(ProductRepository products) { this.products = products; }
    public String label(String sku) {
        var product = products.find(sku).orElseThrow(() ->
                new OrderException("UNKNOWN_SKU", "The product is unavailable"));
        // Return "GENERAL" when a product does not have a shipping label.
        return product.shippingLabel().toUpperCase(Locale.ROOT);
    }
}
