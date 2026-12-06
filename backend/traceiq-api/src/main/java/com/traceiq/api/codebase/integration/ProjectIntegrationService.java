
package com.traceiq.api.codebase.integration;

import com.traceiq.api.codebase.model.RepositoryIndex;
import com.traceiq.api.codebase.service.RepositoryIndexService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
public class ProjectIntegrationService {

    private final RepositoryIndexService indexService;
    private final String allowedProjectRoot;
    private Path canonicalRoot;

    public ProjectIntegrationService(
            RepositoryIndexService indexService,
            @Value("${traceiq.codebase.allowed-root:}")
            String allowedProjectRoot) {

        this.indexService = indexService;
        this.allowedProjectRoot = allowedProjectRoot;
    }

    public RepositoryIndex connectProject()
            throws IOException {
        return indexService.buildIndex(approvedRoot());
    }

    private synchronized Path approvedRoot() throws IOException {
        if (allowedProjectRoot.isBlank()) {
            throw new IllegalStateException(
                    "No authorized project configured"
            );
        }

        Path projectPath = Path.of(allowedProjectRoot)
                .toRealPath();

        if (!Files.isDirectory(projectPath)) {
            throw new IllegalArgumentException(
                    "Project path must be a directory"
            );
        }

        if (!Files.isReadable(projectPath)) {
            throw new IllegalArgumentException(
                    "Project directory is not readable"
            );
        }

        if (canonicalRoot != null && !canonicalRoot.equals(projectPath)) {
            throw new IOException("Authorized project root changed");
        }
        canonicalRoot = projectPath;
        return projectPath;
    }
}
