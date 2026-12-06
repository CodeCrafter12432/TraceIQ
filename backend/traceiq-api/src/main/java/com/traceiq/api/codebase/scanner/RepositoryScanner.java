
package com.traceiq.api.codebase.scanner;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
public class RepositoryScanner {

    private static final Set<String> IGNORED_DIRECTORIES = Set.of(
            ".git",
            ".idea",
            ".vscode",
            "target",
            "build",
            "node_modules",
            ".gradle",
            ".mvn",
            "out"
    );

    private static final int MAX_FILES = 10000;
    private static final long MAX_FILE_SIZE = 1024 * 1024;
    private static final int MAX_DEPTH = 50;

    public List<Path> scanJavaFiles(Path approvedProjectRoot)
            throws IOException {

        Path root = approvedProjectRoot.toRealPath();

        if (!Files.isDirectory(root)) {
            throw new IllegalArgumentException(
                    "Project path must be a directory"
            );
        }

        List<Path> javaFiles = new ArrayList<>();

        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {

            @Override
            public FileVisitResult preVisitDirectory(
                    Path dir,
                    BasicFileAttributes attrs) {

                if (!dir.equals(root)
                        && (IGNORED_DIRECTORIES.contains(
                                dir.getFileName().toString())
                        || Files.isSymbolicLink(dir))) {

                    return FileVisitResult.SKIP_SUBTREE;
                }

                if (root.relativize(dir).getNameCount()
                        > MAX_DEPTH) {

                    return FileVisitResult.SKIP_SUBTREE;
                }

                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(
                    Path file,
                    BasicFileAttributes attrs)
                    throws IOException {

                if (attrs.isRegularFile()
                        && !Files.isSymbolicLink(file)
                        && file.toString().endsWith(".java")
                        && attrs.size() <= MAX_FILE_SIZE
                        && file.toRealPath().startsWith(root)) {

                    if (javaFiles.size() >= MAX_FILES) {
                        throw new IOException(
                                "Project exceeds the Java file limit"
                        );
                    }

                    javaFiles.add(file);
                }

                return FileVisitResult.CONTINUE;
            }
        });

        javaFiles.sort(Path::compareTo);

        return List.copyOf(javaFiles);
    }
}
