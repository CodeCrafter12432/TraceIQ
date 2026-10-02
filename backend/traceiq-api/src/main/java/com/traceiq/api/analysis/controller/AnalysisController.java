package com.traceiq.api.analysis.controller;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.traceiq.api.analysis.dto.AnalysisRequest;
import com.traceiq.api.analysis.dto.AnalysisResponse;
import com.traceiq.api.analysis.service.AnalysisService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/analyses")
public class AnalysisController {

    private final AnalysisService analysisService;

    public AnalysisController(
            AnalysisService analysisService) {

        this.analysisService = analysisService;
    }

    @PostMapping
    public ResponseEntity<AnalysisResponse> analyze(
            @Valid @RequestBody AnalysisRequest request) {

        return ResponseEntity.ok(
                analysisService.analyze(request)
        );
    }

    @GetMapping
    public ResponseEntity<Page<AnalysisResponse>> getMyAnalyses(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return ResponseEntity.ok(
                analysisService.getMyAnalyses(page, size)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<AnalysisResponse> getAnalysis(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                analysisService.getAnalysisById(id)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAnalysis(
            @PathVariable Long id) {

        analysisService.deleteAnalysis(id);

        return ResponseEntity.noContent().build();
    }
}