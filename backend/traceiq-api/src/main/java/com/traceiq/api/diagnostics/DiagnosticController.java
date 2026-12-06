package com.traceiq.api.diagnostics;

import com.traceiq.api.analysis.service.AnalysisService;
import com.traceiq.api.analysis.service.AnalysisService.DiagnosticView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v2/diagnostics")
@SecurityScheme(name = "bearerJwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
@SecurityRequirement(name = "bearerJwt")
public class DiagnosticController {
    private final AnalysisService analyses;

    public DiagnosticController(AnalysisService analyses) {
        this.analyses = analyses;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Queue a runtime exception for asynchronous diagnosis")
    public DiagnosticView submit(@Valid @RequestBody DiagnosticEvent event) {
        return analyses.submitDiagnostic(event);
    }

    @GetMapping
    @Operation(summary = "List diagnostics owned by the authenticated user")
    public Page<DiagnosticView> list(@RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "10") int size) {
        return analyses.getDiagnostics(page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Read an owned diagnostic report and its verification status")
    public ResponseEntity<DiagnosticView> get(@PathVariable Long id) {
        return ResponseEntity.of(analyses.getDiagnostic(id));
    }
}
