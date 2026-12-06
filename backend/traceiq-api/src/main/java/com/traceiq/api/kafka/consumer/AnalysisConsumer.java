package com.traceiq.api.kafka.consumer;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceiq.api.ai.dto.AiAnalysisResponse;
import com.traceiq.api.ai.service.OllamaService;
import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.analysis.entity.AnalysisStatus;
import com.traceiq.api.analysis.repository.AnalysisRepository;
import com.traceiq.api.kafka.event.AnalysisRequestedEvent;
import com.traceiq.api.diagnostics.DiagnosticProcessor;
import com.traceiq.api.investigation.InvestigationProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class AnalysisConsumer {
    private static final Logger LOG = LoggerFactory.getLogger(AnalysisConsumer.class);

    private final AnalysisRepository analysisRepository;
    private final OllamaService ollamaService;
    private final ObjectMapper objectMapper;
    private final DiagnosticProcessor diagnosticProcessor;
    private final InvestigationProcessor investigationProcessor;

    public AnalysisConsumer(
            AnalysisRepository analysisRepository,
            OllamaService ollamaService,
            ObjectMapper objectMapper,
            DiagnosticProcessor diagnosticProcessor, InvestigationProcessor investigationProcessor) {

        this.analysisRepository = analysisRepository;
        this.ollamaService = ollamaService;
        this.diagnosticProcessor = diagnosticProcessor;
        this.investigationProcessor = investigationProcessor;
        this.objectMapper = objectMapper.copy()
                .configure(
                        DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                        true
                );
    }

    @KafkaListener(
            topics = "${traceiq.kafka.analysis-topic:traceiq.analysis.requested}",
            groupId = "${spring.kafka.consumer.group-id:traceiq-analysis-workers}"
    )
    public void processAnalysis(
            AnalysisRequestedEvent event) {

        Long analysisId = event.getAnalysisId();

        Analysis analysis =
                analysisRepository.findWithUserById(analysisId)
                        .orElse(null);

        if (analysis == null || analysis.getStatus() == AnalysisStatus.COMPLETED) {
            return;
        }

        try {

            analysis.setStatus(AnalysisStatus.PROCESSING);
            analysisRepository.save(analysis);

            if (analysis.getInvestigationInput() != null) {
                analysis.setInvestigationError(null);
                investigationProcessor.process(analysis);
                analysis.setInvestigationStage("Investigation completed");
                analysis.setStatus(AnalysisStatus.COMPLETED);
                analysisRepository.save(analysis);
                return;
            }

            if (analysis.getDiagnosticEvent() != null) {
                diagnosticProcessor.process(analysis);
                analysis.setStatus(AnalysisStatus.COMPLETED);
                analysisRepository.save(analysis);
                return;
            }

            String prompt = buildPrompt(analysis);

            String aiResponse =
                    ollamaService.analyze(prompt);

            AiAnalysisResponse aiAnalysis =
                    parseAndValidateAiResponse(aiResponse);

            analysis.setErrorType(
                    aiAnalysis.getErrorType()
            );

            analysis.setSummary(
                    aiAnalysis.getSummary()
            );

            analysis.setPossibleCause(
                    aiAnalysis.getPossibleCause()
            );

            analysis.setSuggestedFix(
                    aiAnalysis.getSuggestedFix()
            );

            analysis.setSeverity(
                    aiAnalysis.getSeverity()
            );

            analysis.setStatus(
                    AnalysisStatus.COMPLETED
            );

            analysisRepository.save(analysis);

        } catch (Exception e) {
            if (analysis.getInvestigationInput() != null) {
                analysis.setInvestigationError("Failed while "
                        + java.util.Objects.toString(analysis.getInvestigationStage(), "processing evidence")
                        + " (" + e.getClass().getSimpleName() + ")");
            }

            if (analysis.getDiagnosticEvent() != null || analysis.getInvestigationInput() != null) {
                LOG.warn("Diagnostic processing attempt failed for ID {} ({})", analysisId,
                        e.getClass().getSimpleName());
            }

            analysis.setStatus(
                    AnalysisStatus.FAILED
            );

            analysisRepository.save(analysis);

            throw new RuntimeException(
                    "Analysis processing failed for ID "
                            + analysisId + " (" + e.getClass().getSimpleName() + ")",
                            analysis.getDiagnosticEvent() == null && analysis.getInvestigationInput() == null ? e : null
            );
        }
    }

    private String buildPrompt(Analysis analysis) {

        return """
                You are TraceIQ, an API debugging assistant.

                Analyze the API information below.

                IMPORTANT GROUNDING RULES:
                - Base your analysis ONLY on information explicitly provided below.
                - The HTTP response body is the strongest evidence.
                - Do NOT invent database records.
                - Do NOT invent application code.
                - Do NOT invent logs.
                - Do NOT assume that a resource does not exist merely because
                  an ID appears in the URL.
                - Do NOT claim a specific root cause unless the provided
                  information supports it.
                - If the exact root cause cannot be determined, explicitly say:
                  "Cannot be determined from the provided information."
                - When suggesting a cause that is not confirmed, clearly
                  describe it as a possibility.
                - Suggested fixes should be practical debugging steps rather
                  than claims about what the application definitely does.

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

                The JSON must contain EXACTLY these fields:

                {
                  "errorType": "string",
                  "summary": "string",
                  "possibleCause": "string",
                  "suggestedFix": "string",
                  "severity": "LOW | MEDIUM | HIGH"
                }

                FIELD RULES:
                - errorType: identify the error explicitly shown in the
                  response, if available.
                - summary: describe what is confirmed by the provided data.
                - possibleCause: give a supported possibility. If unknown,
                  say it cannot be determined from the provided information.
                - suggestedFix: give a practical next debugging step.
                - severity: must be exactly LOW, MEDIUM, or HIGH.

                Do not add any other JSON fields.
                Do not use markdown.
                Do not use code fences.
                Return only the JSON object.
                """.formatted(
                analysis.getMethod(),
                analysis.getUrl(),
                analysis.getStatusCode(),
                analysis.getRequestBody(),
                analysis.getResponseBody()
        );
    }

    private AiAnalysisResponse parseAndValidateAiResponse(
            String aiResponse) {

        if (aiResponse == null || aiResponse.isBlank()) {
            throw new IllegalStateException(
                    "AI returned an empty response"
            );
        }

        if (aiResponse.length() > 10000) {
            throw new IllegalStateException(
                    "AI response is too large"
            );
        }

        try {

            AiAnalysisResponse response =
                    objectMapper.readValue(
                            aiResponse,
                            AiAnalysisResponse.class
                    );

            validateResponse(response);

            return response;

        } catch (JsonProcessingException e) {

            throw new IllegalStateException(
                    "AI returned invalid JSON",
                    e
            );
        }
    }

    private void validateResponse(
            AiAnalysisResponse response) {

        if (response == null) {
            throw new IllegalStateException(
                    "AI response is null"
            );
        }

        validateField(
                response.getErrorType(),
                "errorType"
        );

        validateField(
                response.getSummary(),
                "summary"
        );

        validateField(
                response.getPossibleCause(),
                "possibleCause"
        );

        validateField(
                response.getSuggestedFix(),
                "suggestedFix"
        );

        validateField(
                response.getSeverity(),
                "severity"
        );

        String severity =
                response.getSeverity()
                        .trim()
                        .toUpperCase();

        if (!severity.equals("LOW")
                && !severity.equals("MEDIUM")
                && !severity.equals("HIGH")) {

            throw new IllegalStateException(
                    "Invalid AI severity: "
                            + response.getSeverity()
            );
        }

        response.setSeverity(severity);
    }

    private void validateField(
            String value,
            String fieldName) {

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "AI response field is missing or blank: "
                            + fieldName
            );
        }
    }
}
