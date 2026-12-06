
package com.traceiq.api.codebase.service;

import com.traceiq.api.codebase.model.JavaFileMetadata;
import com.traceiq.api.codebase.model.MethodMetadata;
import com.traceiq.api.codebase.model.RepositoryIndex;
import com.traceiq.api.codebase.parser.JavaSourceParser;
import com.traceiq.api.codebase.scanner.RepositoryScanner;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class RepositoryIndexService {
    private static final long MAX_INDEX_BYTES = 48L * 1024 * 1024;

    private final RepositoryScanner scanner;
    private final JavaSourceParser parser;

    public RepositoryIndexService(
            RepositoryScanner scanner,
            JavaSourceParser parser) {

        this.scanner = scanner;
        this.parser = parser;
    }

    public RepositoryIndex buildIndex(Path approvedRoot)
            throws IOException {

        Path root = approvedRoot.toRealPath();

        List<Path> javaFiles =
                scanner.scanJavaFiles(root);

        Map<String, List<JavaFileMetadata>> classIndex =
                new HashMap<>();

        List<String> failedFiles = new ArrayList<>();

        int indexedFiles = 0;
        int totalMethods = 0;
        long sourceBytes = 0;

        for (Path file : javaFiles) {

            try {
                Path current = file.toRealPath();
                if (!current.equals(file) || !current.startsWith(root)) {
                    throw new IOException("Indexed source moved outside its approved location");
                }
                long size = Files.size(current);
                if (size > 1024L * 1024 || sourceBytes + size > MAX_INDEX_BYTES) {
                    throw new IOException("Source exceeds indexing budget");
                }
                sourceBytes += size;
                JavaFileMetadata metadata = parser.parse(current);

                for (String className : metadata.classNames()) {

                    String qualifiedName =
                            metadata.packageName().isEmpty()
                                    ? className
                                    : metadata.packageName()
                                      + "." + className;

                    classIndex
                            .computeIfAbsent(
                                    qualifiedName,
                                    key -> new ArrayList<>()
                            )
                            .add(metadata);
                }

                indexedFiles++;

                totalMethods += metadata.methods().size();

            } catch (IOException exception) {

                failedFiles.add(
                        root.relativize(file).toString()
                );
            }
        }

        classIndex.replaceAll(
                (key, value) -> List.copyOf(value)
        );

        return new RepositoryIndex(
                root.toString(),
                javaFiles.size(),
                indexedFiles,
                totalMethods,
                Map.copyOf(classIndex),
                List.copyOf(failedFiles)
        );
    }

    public List<JavaFileMetadata> findClass(
            RepositoryIndex index,
            String qualifiedClassName) {

        return index.classes().getOrDefault(
                qualifiedClassName,
                List.of()
        );
    }

    public List<MethodMetadata> findMethods(
            RepositoryIndex index,
            String qualifiedClassName,
            String methodName) {

        String simpleClassName =
                qualifiedClassName.substring(
                        qualifiedClassName.lastIndexOf('.') + 1
                );

        return findClass(index, qualifiedClassName)
                .stream()
                .flatMap(file -> file.methods().stream())
                .filter(method -> method.className()
                        .equals(simpleClassName))
                .filter(method -> method.methodName()
                        .equals(methodName))
                .toList();
    }

    public List<MethodMetadata> findMethodsByLine(
            RepositoryIndex index,
            String qualifiedClassName,
            int lineNumber) {

        String simpleClassName =
                qualifiedClassName.substring(
                        qualifiedClassName.lastIndexOf('.') + 1
                );

        return findClass(index, qualifiedClassName)
                .stream()
                .flatMap(file -> file.methods().stream())
                .filter(method -> method.className()
                        .equals(simpleClassName))
                .filter(method -> method.startLine() > 0)
                .filter(method ->
                        lineNumber >= method.startLine()
                        && lineNumber <= method.endLine())
                .toList();
    }
}
