package com.traceiq.api.diagnostics;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.analysis.entity.AnalysisStatus;
import com.traceiq.api.analysis.repository.AnalysisRepository;
import com.traceiq.api.user.entity.Role;
import com.traceiq.api.user.entity.User;
import com.traceiq.api.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DiagnosticPersistenceTest {
    @Autowired AnalysisRepository analyses;
    @Autowired UserRepository users;
    @Autowired EntityManager entityManager;

    @Test
    void roundTripsJsonAndOnlyListsOwnedDiagnostics() {
        var owner = user();
        var other = user();
        analyses.save(analysis(owner));
        var diagnostic = analysis(owner);
        var event = new DiagnosticEvent("demo", "/fault", "GET", 500, "java.lang.ArithmeticException",
                "/ by zero", "at sample.Fault.divide(Fault.java:4)", Instant.now(), UUID.randomUUID(), "v1");
        var location = new SourceCodeAnalyzer.Location("sample/Fault.java", "sample.Fault",
                "divide", 4, 0, 4, "return 12 / count;", "return 12 / count;");
        var report = new DiagnosticReport(DiagnosticReport.LocationStatus.LOCATION_VERIFIED, location,
                DiagnosticReport.FixStatus.INSUFFICIENT_EVIDENCE, null);
        diagnostic.setDiagnosticEvent(event);
        diagnostic.setDiagnosticReport(report);
        Long id = analyses.saveAndFlush(diagnostic).getId();
        entityManager.clear();

        assertThat(analyses.findWithUserById(id).orElseThrow().getUser().getEmail()).isEqualTo(owner.getEmail());
        var owned = analyses.findByUserAndDiagnosticEventIsNotNull(owner, PageRequest.of(0, 10));
        assertThat(owned.getContent()).singleElement().satisfies(row -> {
            assertThat(row.getDiagnosticEvent()).isEqualTo(event);
            assertThat(row.getDiagnosticReport()).isEqualTo(report);
        });
        assertThat(analyses.findByUserAndDiagnosticEventIsNotNull(other, PageRequest.of(0, 10))).isEmpty();
    }

    private User user() {
        var user = new User("Diagnostic test", UUID.randomUUID() + "@example.test", "unused");
        user.setRole(Role.USER);
        return users.save(user);
    }

    private Analysis analysis(User user) {
        var analysis = new Analysis();
        analysis.setUser(user);
        analysis.setMethod("GET");
        analysis.setUrl("/fault");
        analysis.setStatusCode(500);
        analysis.setStatus(AnalysisStatus.COMPLETED);
        analysis.setCreatedAt(LocalDateTime.now());
        return analysis;
    }
}
