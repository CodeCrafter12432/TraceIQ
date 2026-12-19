package com.traceiq.api.investigation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.analysis.repository.AnalysisRepository;
import com.traceiq.api.codebase.integration.ConnectedProjects;
import com.traceiq.api.codebase.parser.JavaSourceParser;
import com.traceiq.api.codebase.scanner.RepositoryScanner;
import com.traceiq.api.codebase.service.RepositoryIndexService;
import com.traceiq.api.investigation.parser.LogParser;
import com.traceiq.api.user.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InvestigationRuntimeEvidenceTest {
    @Test
    void preservesResolvedHttpReasonOnlyWhenStatusAgrees() {
        String logs = "WARN resolver : Resolved [org.springframework.web.server.ResponseStatusException: 409 CONFLICT \"Capacity exhausted\"]";
        assertThat(InvestigationRuntimeEvidence.interpret(logs, 409)).hasValueSatisfying(result -> {
            assertThat(result.cause()).contains("Capacity exhausted", "does not establish whether");
            assertThat(result.support()).contains("Capacity exhausted");
            assertThat(result.message()).isEqualTo("Capacity exhausted");
        });
        assertThat(InvestigationRuntimeEvidence.interpret(logs, 400)).isEmpty();
    }
    @Test
    void aResolvedClientErrorDoesNotEstablishABusinessDefectOrExpectedBehavior() {
        String logs = """
                DEBUG resolver : Using @ExceptionHandler example.Errors#handle(RuleException)
                WARN resolver : Resolved [example.RuleException: Request rejected]
                """;
        assertThat(InvestigationRuntimeEvidence.interpret(logs, 422)).hasValueSatisfying(observation -> {
            assertThat(observation.exceptionType()).isEqualTo("example.RuleException");
            assertThat(observation.cause()).contains("does not establish whether");
        });
        assertThat(InvestigationRuntimeEvidence.interpret(logs, 200)).isEmpty();
        assertThat(InvestigationRuntimeEvidence.interpret(logs + "WARN: Resolved [example.OtherException: unrelated]", 422))
                .isEmpty();
    }

    @Test
    void recognizesDatabaseUniquenessEvidenceWithoutInventingASourceLocation() {
        String logs = """
                WARN jdbc : SQL Error: 0, SQLState: 23505
                ERROR jdbc : ERROR: duplicate key value violates unique constraint "unique_id"
                WARN resolver : Resolved [org.springframework.dao.DataIntegrityViolationException: Duplicate key]
                """;
        assertThat(InvestigationRuntimeEvidence.interpret(logs, 409)).hasValueSatisfying(observation -> {
            assertThat(observation.exceptionType()).isEqualTo("org.springframework.dao.DataIntegrityViolationException");
            assertThat(observation.cause()).contains("duplicate value");
            assertThat(observation.missing()).contains("application stack frame");
        });
        assertThat(InvestigationRuntimeEvidence.interpret("HTTP 409 DATA_CONFLICT", 409)).isEmpty();
    }

    @Test
    void identifiesJdbcStartupRefusalWithoutAnHttpStatusAndRequiresCorroboration() {
        String logs = """
                WARN jdbc : SQL Error: 0, SQLState: 08001
                org.hibernate.exception.JDBCConnectionException: Connection to localhost:55461 refused.
                """;
        assertThat(InvestigationRuntimeEvidence.interpret(logs, null)).hasValueSatisfying(observation -> {
            assertThat(observation.exceptionType()).isEqualTo("org.hibernate.exception.JDBCConnectionException");
            assertThat(observation.cause()).contains("database endpoint refused");
        });
        assertThat(InvestigationRuntimeEvidence.interpret(logs.replace("08001", "23505"), null)).isEmpty();
        assertThat(InvestigationRuntimeEvidence.interpret("Connection refused", null)).isEmpty();
    }

    @Test
    void keepsTheBootstrapFrameFromBecomingAnInventedSourceDefect(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("Application.java"), """
                package example;
                class Application {
                    static void main(String[] args) { start(); }
                }
                """);
        var index = new RepositoryIndexService(new RepositoryScanner(), new JavaSourceParser()).buildIndex(root);
        var projectId = UUID.randomUUID();
        var projects = mock(ConnectedProjects.class);
        when(projects.index("owner@example.test", projectId)).thenReturn(index);
        var processor = new InvestigationProcessor(null, new LogParser(), new SourceMapper(),
                new RepositoryEvidence(), null, new ObjectMapper(), "", "",
                URI.create("http://127.0.0.1:11434"), projects, mock(AnalysisRepository.class));
        var analysis = new Analysis();
        var user = new User();
        user.setEmail("owner@example.test");
        analysis.setUser(user);
        analysis.setInvestigationInput(new InvestigationInput("""
                WARN jdbc : SQL Error: 0, SQLState: 08001
                org.hibernate.exception.JDBCConnectionException: Connection to localhost:55461 refused.
                    at example.Application.main(Application.java:3)
                """, null, null, null, null, null, null, projectId, "LOGS", null));

        processor.process(analysis);

        var report = analysis.getInvestigationReport();
        assertThat(report.reportedLocations()).isEmpty();
        assertThat(report.rankedLocations()).isEmpty();
        assertThat(report.finding().cause()).contains("database endpoint refused");
        assertThat(report.finding().replacement()).isEmpty();
        assertThat(report.validation()).isEqualTo("NOT_VALIDATED");
    }
}
