package com.traceiq.api.codebase.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class ConnectedProjectsTest {
    @TempDir Path workspace;

    @Test
    void acceptsARealChildAndRejectsRelativeTraversalAndOutsideDirectories() throws Exception {
        Path base = Files.createDirectory(workspace.resolve("approved")).toRealPath();
        Path project = Files.createDirectory(base.resolve("project")).toRealPath();
        assertThat(ConnectedProjects.approvedPath(base.toString(), project.toString())).isEqualTo(project);
        assertThatThrownBy(() -> ConnectedProjects.approvedPath(base.toString(), "project"))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> ConnectedProjects.approvedPath(base.toString(), workspace.toString()))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> ConnectedProjects.approvedPath(base.toString(), project.resolve("..").toString()))
                .isInstanceOf(ResponseStatusException.class);
    }
}
