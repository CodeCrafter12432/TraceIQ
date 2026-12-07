package com.example.orders;
import org.springframework.stereotype.Service;
@Service
public class OrderService {
    private final QuantityPolicy policy;
    private final ShippingService shipping;
    private final PricingService pricing;
    public OrderService(QuantityPolicy policy, ShippingService shipping, PricingService pricing) {
        this.policy = policy;
        this.shipping = shipping;
        this.pricing = pricing;
    }
    public OrderReceipt reserve(OrderRequest request) {
        policy.check(request.units());
        return new OrderReceipt(request.sku(), request.units(), shipping.label(request.sku()), 0);
    }
    public OrderReceipt quote(OrderRequest request) {
        policy.check(request.units());
        String label = shipping.label(request.sku());
        return new OrderReceipt(request.sku(), request.units(), label, pricing.unitPrice(request.sku(), request.units()));
    }
}
