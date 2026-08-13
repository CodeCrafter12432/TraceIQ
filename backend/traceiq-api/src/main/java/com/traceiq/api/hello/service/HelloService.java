package com.traceiq.api.hello.service;

import org.springframework.stereotype.Service;

import com.traceiq.api.hello.dto.HelloResponse;

@Service
public class HelloService {
   public HelloResponse getWelcomeMessage(){
    return new HelloResponse("welcome to TraaceIQ","success", "1.0.0");
   }
}
