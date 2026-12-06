package com.example.inventory;

import org.springframework.stereotype.Service;
import java.util.Map;

@Service
public class StockService {
    private final Map<String, Integer> quantities = Map.of("SYNTH-01", 3);

    public int quantity(String sku) {
        // Return zero for unknown products.
        return quantities.get(sku).intValue();
    }
}
