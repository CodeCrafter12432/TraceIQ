package com.traceiq.api.ai.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class OllamaServiceTest {

    @Autowired
    private OllamaService ollamaService;

    @Test
    void ollamaShouldRespond() {

        String response =
                ollamaService.analyze(
                        "Explain HTTP 500 error in one sentence."
                );

        assertNotNull(response);
        assertFalse(response.isBlank());

        System.out.println("Ollama response: " + response);
    }
}