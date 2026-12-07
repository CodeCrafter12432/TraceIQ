package com.traceiq.api.ai.service;

import java.util.List;
import java.util.Map;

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

        return chat(request);
    }

    public String analyzeStructured(String instructions, String input, Map<String, Object> schema) {
        return chat(Map.of(
                "model", model,
                "messages", List.of(new OllamaMessage("system", instructions), new OllamaMessage("user", input)),
                "stream", false,
                "format", schema,
                "options", Map.of("temperature", 0, "num_ctx", 2048, "num_predict", 640)));
    }

    public String selectInvestigationEvidence(String instructions, String input, Map<String, Object> schema) {
        return chat(Map.of("model", model,
                "messages", List.of(new OllamaMessage("system", instructions), new OllamaMessage("user", input)),
                "stream", false, "format", schema,
                "options", Map.of("temperature", 0, "num_ctx", 4096, "num_predict", 1024)), true);
    }

    private String chat(Object request) {
        return chat(request, false);
    }

    private String chat(Object request, boolean rejectTruncation) {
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

        if (rejectTruncation && (!response.isDone() || "length".equals(response.getDoneReason()))) {
            throw new IllegalStateException("Ollama did not complete the investigation response");
        }
        return response.getMessage().getContent();
    }
}
