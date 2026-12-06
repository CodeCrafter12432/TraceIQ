
package com.traceiq.api.codebase.parser;

import com.traceiq.api.codebase.model.JavaFileMetadata;
import com.traceiq.api.codebase.model.MethodMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class JavaSourceParserTest {

    @TempDir
    Path tempDir;

    private final JavaSourceParser parser =
            new JavaSourceParser();

    private Path createSampleFile() throws IOException {

        String source = """
                package com.bank;

                import org.springframework.web.bind.annotation.GetMapping;

                public class AccountController {

                    @GetMapping("/balance")
                    public double getBalance() {
                        return accountService.getBalance();
                    }
                }
                """;

        return Files.writeString(
                tempDir.resolve("AccountController.java"),
                source
        );
    }

    @Test
    void shouldExtractPackageName() throws IOException {

        JavaFileMetadata result =
                parser.parse(createSampleFile());

        assertEquals("com.bank", result.packageName());
    }

    @Test
    void shouldExtractClassName() throws IOException {

        JavaFileMetadata result =
                parser.parse(createSampleFile());

        assertTrue(result.classNames()
                .contains("AccountController"));
    }

    @Test
    void shouldExtractMethodDetails() throws IOException {

        JavaFileMetadata result =
                parser.parse(createSampleFile());

        assertEquals(1, result.methods().size());

        MethodMetadata method = result.methods().get(0);

        assertEquals("getBalance", method.methodName());
        assertEquals("double", method.returnType());
        assertEquals("AccountController", method.className());
    }

    @Test
    void shouldExtractAnnotations() throws IOException {

        JavaFileMetadata result =
                parser.parse(createSampleFile());

        MethodMetadata method = result.methods().get(0);

        assertTrue(method.annotations().stream()
                .anyMatch(a -> a.contains("GetMapping")));

        assertTrue(method.annotations().stream()
                .anyMatch(a -> a.contains("/balance")));
    }

    @Test
    void shouldExtractExactLineNumbers() throws IOException {

        JavaFileMetadata result =
                parser.parse(createSampleFile());

        MethodMetadata method = result.methods().get(0);

        assertEquals(7, method.startLine());
        assertEquals(10, method.endLine());
    }

    @Test
    void shouldExtractMethodCalls() throws IOException {

        JavaFileMetadata result =
                parser.parse(createSampleFile());

        MethodMetadata method = result.methods().get(0);

        assertTrue(method.methodCalls()
                .contains("accountService.getBalance()"));
    }

    @Test
    void shouldExtractSourceCode() throws IOException {

        JavaFileMetadata result =
                parser.parse(createSampleFile());

        MethodMetadata method = result.methods().get(0);

        assertTrue(method.sourceCode()
                .contains("return accountService.getBalance();"));
    }

    @Test
    void shouldExtractImports() throws IOException {

        JavaFileMetadata result =
                parser.parse(createSampleFile());

        assertTrue(result.imports().stream()
                .anyMatch(i -> i.contains("GetMapping")));
    }

    @Test
    void shouldRejectInvalidJavaSource() throws IOException {

        Path file = Files.writeString(
                tempDir.resolve("Invalid.java"),
                "public class { invalid code"
        );

        assertThrows(IOException.class,
                () -> parser.parse(file));
    }
}
