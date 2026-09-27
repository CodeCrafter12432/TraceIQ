package com.traceiq.api.analysis.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceiq.api.ai.dto.AiAnalysisResponse;
import com.traceiq.api.ai.service.OllamaService;
import com.traceiq.api.analysis.dto.AnalysisRequest;
import com.traceiq.api.analysis.dto.AnalysisResponse;
import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.analysis.repository.AnalysisRepository;
import com.traceiq.api.user.entity.User;
import com.traceiq.api.user.repository.UserRepository;

@Service
public class AnalysisService {

    private final AnalysisRepository analysisRepository;
    private final UserRepository userRepository;
    private final OllamaService ollamaService;
    private final ObjectMapper objectMapper;

    public AnalysisService(
            AnalysisRepository analysisRepository,
            UserRepository userRepository,
            OllamaService ollamaService,
            ObjectMapper objectMapper) {

        this.analysisRepository = analysisRepository;
        this.userRepository = userRepository;
        this.ollamaService = ollamaService;
        this.objectMapper = objectMapper;
    }

    public AnalysisResponse analyze(AnalysisRequest request) {

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        String prompt = buildPrompt(request);

        String aiResponse = ollamaService.analyze(prompt);

        AiAnalysisResponse aiAnalysis =
                parseAiResponse(aiResponse);

        Analysis analysis = new Analysis();

        analysis.setUser(user);
        analysis.setMethod(request.getMethod());
        analysis.setUrl(request.getUrl());
        analysis.setStatusCode(request.getStatusCode());

        analysis.setErrorType(aiAnalysis.getErrorType());
        analysis.setSummary(aiAnalysis.getSummary());
        analysis.setPossibleCause(aiAnalysis.getPossibleCause());
        analysis.setSuggestedFix(aiAnalysis.getSuggestedFix());
        analysis.setSeverity(aiAnalysis.getSeverity());

        analysis.setCreatedAt(LocalDateTime.now());

        Analysis savedAnalysis =
                analysisRepository.save(analysis);

        return mapToResponse(savedAnalysis);
    }

    private String buildPrompt(AnalysisRequest request) {

    return """
            You are TraceIQ, an API debugging assistant.

            Analyze the API information below.

            IMPORTANT:
            - Base your analysis ONLY on the information explicitly provided.
            - Do NOT assume that a resource does not exist just because an ID appears in the URL.
            - Do NOT invent database records, application behavior, logs, or facts that are not provided.
            - If the exact root cause cannot be determined, say that it cannot be determined from the provided information.
            - Treat the response body and error message as the primary evidence.
            - Distinguish between confirmed information and possible causes.

            HTTP Method:
            %s

            URL:
            %s

            HTTP Status Code:
            %s

            Request Body:
            %s

            Response Body:
            %s

            Return ONLY valid JSON.

            The JSON must contain exactly these fields:

            {
              "errorType": "string",
              "summary": "string",
              "possibleCause": "string",
              "suggestedFix": "string",
              "severity": "LOW | MEDIUM | HIGH"
            }

            Rules:
            - errorType should be based on the actual error message or response.
            - summary should describe what is confirmed by the response.
            - possibleCause should describe a likely cause without inventing facts.
            - suggestedFix should provide a practical debugging step.
            - severity must be LOW, MEDIUM, or HIGH.
            - Do not include markdown.
            - Do not include ```json.
            - Return only JSON.
            """.formatted(
                    request.getMethod(),
                    request.getUrl(),
                    request.getStatusCode(),
                    request.getRequestBody(),
                    request.getResponseBody()
            );
}

    private AiAnalysisResponse parseAiResponse(String aiResponse) {

        try {
            return objectMapper.readValue(
                    aiResponse,
                    AiAnalysisResponse.class
            );

        } catch (JsonProcessingException e) {

            throw new RuntimeException(
                    "Failed to parse Ollama response",
                    e
            );
        }
    }

    private AnalysisResponse mapToResponse(Analysis analysis) {

        AnalysisResponse response =
                new AnalysisResponse();

        response.setId(analysis.getId());
        response.setMethod(analysis.getMethod());
        response.setUrl(analysis.getUrl());
        response.setStatusCode(analysis.getStatusCode());
        response.setErrorType(analysis.getErrorType());
        response.setSummary(analysis.getSummary());
        response.setPossibleCause(analysis.getPossibleCause());
        response.setSuggestedFix(analysis.getSuggestedFix());
        response.setSeverity(analysis.getSeverity());
        response.setCreatedAt(analysis.getCreatedAt());

        return response;
    }

    public List<AnalysisResponse> getMyAnalyses() {

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        return analysisRepository
                .findByUserOrderByCreatedAtDesc(user)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }
}