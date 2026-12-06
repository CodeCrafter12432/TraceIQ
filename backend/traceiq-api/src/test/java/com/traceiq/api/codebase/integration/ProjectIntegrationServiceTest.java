
package com.traceiq.api.codebase.integration;

import com.traceiq.api.codebase.model.RepositoryIndex;
import com.traceiq.api.codebase.parser.JavaSourceParser;
import com.traceiq.api.codebase.scanner.RepositoryScanner;
import com.traceiq.api.codebase.service.RepositoryIndexService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ProjectIntegrationServiceTest {

    @TempDir
    Path projectRoot;

    private RepositoryIndexService indexService;

    @BeforeEach
    void setUp() {

        indexService = new RepositoryIndexService(
                new RepositoryScanner(),
                new JavaSourceParser()
        );
    }

    private void createSampleProject(Path root)
            throws IOException {

        Path file = root.resolve(
                "src/main/java/com/bank/AccountService.java"
        );

        Files.createDirectories(file.getParent());

        Files.writeString(file, """
                package com.bank;

                public class AccountService {

                    public int getBalance() {
                        return 1000;
                    }
                }
                """);
    }

    @Test
    void shouldConnectValidProject()
            throws IOException {

        createSampleProject(projectRoot);

        ProjectIntegrationService service =
                new ProjectIntegrationService(
                        indexService,
                        projectRoot.toString()
                );

        RepositoryIndex index =
                service.connectProject();

        assertEquals(1, index.totalFiles());
        assertEquals(1, index.indexedFiles());
        assertEquals(1, index.totalMethods());
    }

    @Test
    void shouldRejectUnconfiguredProject() {

        ProjectIntegrationService service =
                new ProjectIntegrationService(
                        indexService,
                        ""
                );

        assertThrows(
                IllegalStateException.class,
                service::connectProject
        );
    }

    @Test
    void shouldRejectNonexistentDirectory() {

        Path invalidPath =
                projectRoot.resolve("missing-project");

        ProjectIntegrationService service =
                new ProjectIntegrationService(
                        indexService,
                        invalidPath.toString()
                );

        assertThrows(
                IOException.class,
                service::connectProject
        );
    }

    @Test
    void shouldRejectFileInsteadOfDirectory()
            throws IOException {

        Path file = projectRoot.resolve("sample.txt");

        Files.writeString(file, "Not a directory");

        ProjectIntegrationService service =
                new ProjectIntegrationService(
                        indexService,
                        file.toString()
                );

        assertThrows(
                IllegalArgumentException.class,
                service::connectProject
        );
    }

    @Test
    void shouldHandleEmptyProject()
            throws IOException {

        ProjectIntegrationService service =
                new ProjectIntegrationService(
                        indexService,
                        projectRoot.toString()
                );

        RepositoryIndex index =
                service.connectProject();

        assertEquals(0, index.totalFiles());
        assertEquals(0, index.totalMethods());
    }

    @Test
    void shouldSupportPathsWithSpaces()
            throws IOException {

        Path bankingProject =
                projectRoot.resolve("Banking Application");

        createSampleProject(bankingProject);

        ProjectIntegrationService service =
                new ProjectIntegrationService(
                        indexService,
                        bankingProject.toString()
                );

        RepositoryIndex index =
                service.connectProject();

        assertEquals(1, index.indexedFiles());
        assertEquals(1, index.totalMethods());
    }
}
