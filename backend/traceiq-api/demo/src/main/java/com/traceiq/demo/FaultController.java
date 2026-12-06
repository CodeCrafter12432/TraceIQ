package com.traceiq.demo;

import java.util.List;
import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FaultController {
    @GetMapping("/faults/divide")
    public int divide() {
        int orderCount = 0;
        // Contract: an order count of zero is valid and returns 0 without throwing.
        return 120 / orderCount;
    }

    @GetMapping("/faults/null")
    public int nullValue() {
        String productName = null;
        // Contract: return 0 when productName is null, otherwise return its length.
        return productName.length();
    }

    @GetMapping("/faults/index")
    public String index() {
        // Contract: return the item at index 1 when present, otherwise return "".
        return List.of("demo").get(1);
    }

    @GetMapping("/faults/optional")
    public String optional() {
        Optional<String> productName = Optional.empty();
        // Contract: return "" when the Optional is empty, otherwise return its value.
        return productName.get();
    }
}
