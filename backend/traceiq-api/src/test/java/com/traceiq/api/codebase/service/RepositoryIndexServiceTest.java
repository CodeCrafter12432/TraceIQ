
package com.traceiq.api.codebase.service;

import com.traceiq.api.codebase.model.RepositoryIndex;
import com.traceiq.api.codebase.parser.JavaSourceParser;
import com.traceiq.api.codebase.scanner.RepositoryScanner;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryIndexServiceTest {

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

    private void createJavaFile(
            String relativePath,
            String content) throws IOException {

        Path file = projectRoot.resolve(relativePath);

        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private RepositoryIndex createSampleIndex()
            throws IOException {

        createJavaFile(
                "src/main/java/com/bank/AccountService.java",
                """
                package com.bank;

                public class AccountService {
                    public int getBalance() {
                        return 100;
                    }

                    public void closeAccount() {
                    }
                }
                """
        );

        createJavaFile(
                "src/main/java/com/bank/AccountController.java",
                """
                package com.bank;

                public class AccountController {
                    public void getAccount() {
                    }
                }
                """
        );

        return indexService.buildIndex(projectRoot);
    }

    @Test
    void shouldIndexMultipleJavaFiles()
            throws IOException {

        RepositoryIndex index = createSampleIndex();

        assertEquals(2, index.totalFiles());
        assertEquals(2, index.indexedFiles());
        assertEquals(3, index.totalMethods());
        assertTrue(index.failedFiles().isEmpty());
    }

    @Test
    void shouldFindClassByQualifiedName()
            throws IOException {

        RepositoryIndex index = createSampleIndex();

        var result = indexService.findClass(
                index,
                "com.bank.AccountService"
        );

        assertEquals(1, result.size());

        assertTrue(
                result.get(0).classNames()
                        .contains("AccountService")
        );
    }

    @Test
    void shouldFindMethodByName()
            throws IOException {

        RepositoryIndex index = createSampleIndex();

        var result = indexService.findMethods(
                index,
                "com.bank.AccountService",
                "getBalance"
        );

        assertEquals(1, result.size());
        assertEquals(
                "getBalance",
                result.get(0).methodName()
        );
    }

    @Test
    void shouldFindMethodByLineNumber()
            throws IOException {

        RepositoryIndex index = createSampleIndex();

        var result = indexService.findMethodsByLine(
                index,
                "com.bank.AccountService",
                5
        );

        assertEquals(1, result.size());
        assertEquals(
                "getBalance",
                result.get(0).methodName()
        );
    }

    @Test
    void shouldReturnEmptyForUnknownClass()
            throws IOException {

        RepositoryIndex index = createSampleIndex();

        assertTrue(
                indexService.findClass(
                        index,
                        "com.bank.UnknownService"
                ).isEmpty()
        );
    }

    @Test
    void shouldReturnEmptyForUnknownMethod()
            throws IOException {

        RepositoryIndex index = createSampleIndex();

        assertTrue(
                indexService.findMethods(
                        index,
                        "com.bank.AccountService",
                        "unknownMethod"
                ).isEmpty()
        );
    }

    @Test
    void shouldPreserveDuplicateQualifiedClasses()
            throws IOException {

        String source = """
                package com.bank;

                public class AccountService {
                    public int getBalance() {
                        return 100;
                    }
                }
                """;

        createJavaFile(
                "module1/src/main/java/com/bank/AccountService.java",
                source
        );

        createJavaFile(
                "module2/src/main/java/com/bank/AccountService.java",
                source
        );

        RepositoryIndex index =
                indexService.buildIndex(projectRoot);

        assertEquals(
                2,
                indexService.findClass(
                        index,
                        "com.bank.AccountService"
                ).size()
        );
    }

    @Test
    void shouldHandleEmptyRepository()
            throws IOException {

        RepositoryIndex index =
                indexService.buildIndex(projectRoot);

        assertEquals(0, index.totalFiles());
        assertEquals(0, index.indexedFiles());
        assertEquals(0, index.totalMethods());
        assertTrue(index.classes().isEmpty());
    }
}
