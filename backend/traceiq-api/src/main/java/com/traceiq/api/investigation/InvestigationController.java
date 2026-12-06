package com.traceiq.api.investigation;

import com.traceiq.api.analysis.service.AnalysisService;
import com.traceiq.api.analysis.service.AnalysisService.InvestigationView;
import com.traceiq.api.codebase.integration.ConnectedProjects;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.Principal;
import java.util.Map;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v3/investigations")
public class InvestigationController {
    private final AnalysisService analyses;
    private final InvestigationProcessor processor;
    private final ConnectedProjects projects;

    public InvestigationController(AnalysisService analyses, InvestigationProcessor processor, ConnectedProjects projects) {
        this.analyses = analyses;
        this.processor = processor;
        this.projects = projects;
    }

    public record ConnectRequest(@NotBlank @Size(max = 100) String name,
                                 @NotBlank @Size(max = 500) String path, boolean approved) {}

    @GetMapping("/projects")
    public List<ConnectedProjects.Summary> projects(Principal user) { return projects.list(user.getName()); }

    @PostMapping("/projects")
    public ConnectedProjects.Summary connect(Principal user, @Valid @RequestBody ConnectRequest request) throws IOException {
        return projects.connect(user.getName(), request.name(), request.path(), request.approved());
    }

    @PostMapping("/projects/{id}/index")
    public ConnectedProjects.Summary reindex(Principal user, @PathVariable UUID id) throws IOException {
        return projects.reindex(user.getName(), id);
    }

    @DeleteMapping("/projects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(Principal user, @PathVariable UUID id) { projects.disconnect(user.getName(), id); }

    @GetMapping("/project")
    public InvestigationProcessor.ProjectSummary project(Principal user) throws IOException {
        return processor.project(user.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public InvestigationView submit(Principal user, @Valid @RequestBody InvestigationInput request) {
        if (request.projectId() == null) processor.authorize(user.getName());
        else projects.authorize(user.getName(), request.projectId());
        return analyses.submitInvestigation(request);
    }

    @GetMapping
    public ResponseEntity<Page<InvestigationView>> list(@RequestParam(defaultValue = "0") int page) {
        return page < 0 ? ResponseEntity.badRequest().build() : ResponseEntity.ok(analyses.investigations(page));
    }

    @GetMapping("/{id}")
    public ResponseEntity<InvestigationView> get(@PathVariable Long id) {
        return ResponseEntity.of(analyses.investigation(id));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> invalidBody() {
        return ResponseEntity.badRequest().body(Map.of("message", "Provide a valid JSON investigation request"));
    }

    @ExceptionHandler(IOException.class)
    public ResponseEntity<Map<String, String>> projectReadError() {
        return ResponseEntity.unprocessableEntity().body(Map.of("message", "The approved project could not be read or indexed"));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> accessError(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(Map.of("message", error.getReason()));
    }
}
