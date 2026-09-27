package com.traceiq.api.ai.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.traceiq.api.ai.dto.OllamaChatRequest;
import com.traceiq.api.ai.dto.OllamaChatResponse;
import com.traceiq.api.ai.dto.OllamaMessage;

@Service
public class OllamaService {

    private final RestClient ollamaRestClient;
    private final String model;

    public OllamaService(
            RestClient ollamaRestClient,
            @Value("${ollama.model}") String model) {

        this.ollamaRestClient = ollamaRestClient;
        this.model = model;
    }

    public String analyze(String prompt) {

        OllamaMessage message =
                new OllamaMessage("user", prompt);

        OllamaChatRequest request =
                new OllamaChatRequest(
                        model,
                        List.of(message),
                        false,
                        "json"
                );

        OllamaChatResponse response =
                ollamaRestClient
                        .post()
                        .uri("/api/chat")
                        .body(request)
                        .retrieve()
                        .body(OllamaChatResponse.class);

        if (response == null
                || response.getMessage() == null
                || response.getMessage().getContent() == null) {

            throw new IllegalStateException(
                    "Ollama returned an empty response"
            );
        }

        return response.getMessage().getContent();
    }
}