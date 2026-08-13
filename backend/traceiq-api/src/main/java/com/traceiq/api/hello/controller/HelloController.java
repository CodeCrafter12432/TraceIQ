package com.traceiq.api.hello.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.traceiq.api.hello.dto.HelloResponse;

@RestController
@RequestMapping("/api/v1/hello")
public class HelloController {

   @GetMapping
public ResponseEntity<HelloResponse> sayHello() {

    HelloResponse response = new HelloResponse(
            "Welcome to TraceIQ!",
            "SUCCESS",
            "1.0.0"
    );

    return ResponseEntity.ok(response);
}
}