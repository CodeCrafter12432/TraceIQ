package com.example.orders;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;
    public OrderController(OrderService orders) { this.orders = orders; }
    @PostMapping("/reservations")
    public OrderReceipt reserve(@RequestBody OrderRequest request) { return orders.reserve(request); }
    @PostMapping("/quotes")
    public OrderReceipt quote(@RequestBody OrderRequest request) { return orders.quote(request); }
}
