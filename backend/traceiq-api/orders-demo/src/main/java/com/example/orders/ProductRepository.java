package com.example.orders;
import org.springframework.stereotype.Repository;
import java.util.Map;
import java.util.Optional;
@Repository
public class ProductRepository {
    private final Map<String, Product> catalog = Map.of(
            "SKU-GIFT", new Product("SKU-GIFT", null, 600),
            "SKU-TEA", new Product("SKU-TEA", "ambient", 600));
    public Optional<Product> find(String sku) {
        return Optional.ofNullable(catalog.get(sku));
    }
}
