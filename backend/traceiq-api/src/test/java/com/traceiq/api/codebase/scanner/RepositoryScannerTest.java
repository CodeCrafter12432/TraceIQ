
package com.traceiq.api.codebase.scanner;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryScannerTest {

    @TempDir
    Path tempDir;

    private final RepositoryScanner scanner =
            new RepositoryScanner();

    @Test
    void shouldDiscoverJavaFiles() throws IOException {

        Path src = Files.createDirectories(
                tempDir.resolve("src/main/java"));

        Path controller = Files.createFile(
                src.resolve("CustomerController.java"));

        Path service = Files.createFile(
                src.resolve("CustomerService.java"));

        List<Path> result = scanner.scanJavaFiles(tempDir);

        assertEquals(2, result.size());
        assertTrue(result.contains(controller.toRealPath()));
        assertTrue(result.contains(service.toRealPath()));
    }

    @Test
    void shouldIgnoreNonJavaFiles() throws IOException {

        Files.createFile(tempDir.resolve("README.md"));
        Files.createFile(tempDir.resolve("pom.xml"));
        Files.createFile(tempDir.resolve(".env"));
        Files.createFile(tempDir.resolve("Customer.java"));

        List<Path> result = scanner.scanJavaFiles(tempDir);

        assertEquals(1, result.size());

        assertEquals("Customer.java",
                result.get(0).getFileName().toString());
    }

    @Test
    void shouldIgnoreUnnecessaryDirectories()
            throws IOException {

        Path target = Files.createDirectories(
                tempDir.resolve("target"));

        Path git = Files.createDirectories(
                tempDir.resolve(".git"));

        Files.createFile(target.resolve("Generated.java"));
        Files.createFile(git.resolve("Hidden.java"));
        Files.createFile(tempDir.resolve("Customer.java"));

        List<Path> result = scanner.scanJavaFiles(tempDir);

        assertEquals(1, result.size());

        assertEquals("Customer.java",
                result.get(0).getFileName().toString());
    }

    @Test
    void shouldReturnEmptyListForEmptyProject()
            throws IOException {

        List<Path> result = scanner.scanJavaFiles(tempDir);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldRejectInvalidProjectPath() {

        Path invalidPath = tempDir.resolve("missing");

        assertThrows(IOException.class,
                () -> scanner.scanJavaFiles(invalidPath));
    }

    @Test
    void shouldRejectFileAsProjectRoot()
            throws IOException {

        Path file = Files.createFile(
                tempDir.resolve("Customer.java"));

        assertThrows(IllegalArgumentException.class,
                () -> scanner.scanJavaFiles(file));
    }
}
