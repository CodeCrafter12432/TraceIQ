package com.traceiq.api.codebase.integration;

import com.traceiq.api.codebase.service.RepositoryIndexService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConnectedProjectsTest {
    @TempDir Path workspace;

    @Test
    void sharesOperatorApprovedProjectsButReservesManagementAndRechecksThePath() throws Exception {
        Path root = Files.createDirectory(workspace.resolve("project")).toRealPath();
        var repository = mock(ConnectedProjectRepository.class);
        var indexer = mock(RepositoryIndexService.class);
        var project = new ConnectedProject("operator", "Food delivery", root.toString());
        when(repository.findByOwnerOrderByName("operator")).thenReturn(List.of(project));
        when(repository.findByIdAndOwner(project.id, "operator")).thenReturn(Optional.of(project));
        var catalog = new ConnectedProjects(repository, indexer, workspace.toString(), "operator");

        assertThat(catalog.list("member")).singleElement().satisfies(summary -> {
            assertThat(summary.id()).isEqualTo(project.id);
            assertThat(summary.root()).isNull();
            assertThat(summary.manageable()).isFalse();
        });
        assertThat(catalog.list("operator")).singleElement().satisfies(summary -> {
            assertThat(summary.root()).isEqualTo(root.toString());
            assertThat(summary.manageable()).isTrue();
        });
        catalog.authorize("member", project.id);
        catalog.index("member", project.id);
        verify(indexer).buildIndex(root);
        assertThatThrownBy(() -> catalog.list(null)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("401");
        assertThatThrownBy(() -> catalog.connect("member", "Other", root.toString(), true))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        assertThatThrownBy(() -> catalog.reindex("member", project.id))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        assertThatThrownBy(() -> catalog.disconnect("member", project.id))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        verify(repository, never()).delete(any());
        Files.delete(root);
        assertThatThrownBy(() -> catalog.authorize("member", project.id))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
    }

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
