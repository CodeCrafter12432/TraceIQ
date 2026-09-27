package com.traceiq.api.analysis.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.traceiq.api.analysis.dto.AnalysisRequest;
import com.traceiq.api.analysis.dto.AnalysisResponse;
import com.traceiq.api.analysis.service.AnalysisService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/analyses")
public class AnalysisController {

    private final AnalysisService analysisService;

    public AnalysisController(AnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping
    public ResponseEntity<AnalysisResponse> analyze(
            @Valid @RequestBody AnalysisRequest request) {

        return ResponseEntity.ok(
                analysisService.analyze(request)
        );
    }
}