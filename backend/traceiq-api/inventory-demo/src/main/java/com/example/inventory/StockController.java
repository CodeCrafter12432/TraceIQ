package com.example.inventory;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/stock")
public class StockController {
    private final StockService stock;

    public StockController(StockService stock) {
        this.stock = stock;
    }

    @GetMapping("/{sku}")
    public int get(@PathVariable String sku) {
        return stock.quantity(sku);
    }
}
