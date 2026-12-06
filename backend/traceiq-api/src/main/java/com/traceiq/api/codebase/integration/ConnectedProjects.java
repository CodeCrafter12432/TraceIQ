package com.traceiq.api.codebase.integration;

import com.traceiq.api.codebase.model.RepositoryIndex;
import com.traceiq.api.codebase.service.RepositoryIndexService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Service
public class ConnectedProjects {
    private final ConnectedProjectRepository projects;
    private final RepositoryIndexService indexer;
    private final String allowedBase;
    private final String localOwner;
    private Path canonicalBase;

    public ConnectedProjects(ConnectedProjectRepository projects, RepositoryIndexService indexer,
            @Value("${traceiq.codebase.projects-base:}") String allowedBase,
            @Value("${traceiq.codebase.owner:}") String localOwner) {
        this.projects = projects;
        this.indexer = indexer;
        this.allowedBase = allowedBase;
        this.localOwner = localOwner;
    }

    public record Summary(UUID id, String name, String root, int files, int classes, int methods, int failedFiles) {}

    public List<Summary> list(String owner) {
        return projects.findByOwnerOrderByName(owner).stream().map(this::summary).toList();
    }

    public synchronized Summary connect(String owner, String name, String path, boolean approved) throws IOException {
        if (!approved) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confirm read-only access first");
        if (localOwner.isBlank() || !localOwner.equals(owner)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account cannot approve local directories");
        }
        Path canonical = approvedPath(base(), path);
        var row = projects.findByOwnerAndRoot(owner, canonical.toString())
                .orElseGet(() -> new ConnectedProject(owner, name, canonical.toString()));
        row.name = name;
        return indexAndSave(row, canonical);
    }

    public Summary reindex(String owner, UUID id) throws IOException {
        var row = require(owner, id);
        return indexAndSave(row, verify(row));
    }

    public void disconnect(String owner, UUID id) {
        projects.delete(require(owner, id));
    }

    public void authorize(String owner, UUID id) {
        require(owner, id);
    }

    public RepositoryIndex index(String owner, UUID id) throws IOException {
        return indexer.buildIndex(verify(require(owner, id)));
    }

    private Summary indexAndSave(ConnectedProject row, Path root) throws IOException {
        var index = indexer.buildIndex(root);
        row.files = index.indexedFiles();
        row.classes = index.classes().size();
        row.methods = index.totalMethods();
        row.failedFiles = index.failedFiles().size();
        return summary(projects.save(row));
    }

    private Path verify(ConnectedProject row) {
        Path current = approvedPath(base(), row.root);
        if (!current.toString().equals(row.root)) throw denied();
        return current;
    }

    private synchronized String base() {
        if (allowedBase.isBlank()) throw denied();
        try {
            Path resolved = Path.of(allowedBase).toRealPath();
            if (canonicalBase != null && !canonicalBase.equals(resolved)) throw denied();
            canonicalBase = resolved;
            return resolved.toString();
        } catch (IOException | InvalidPathException error) { throw denied(); }
    }

    private ConnectedProject require(String owner, UUID id) {
        return projects.findByIdAndOwner(id, owner).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Project is unavailable for this account"));
    }

    static Path approvedPath(String base, String input) {
        if (base.isBlank() || input == null) throw denied();
        try {
            Path requested = Path.of(input);
            Path boundary = Path.of(base).toRealPath();
            if (!requested.isAbsolute() || !requested.normalize().equals(requested)) throw denied();
            Path root = requested.toRealPath();
            if (root.equals(boundary) || !root.startsWith(boundary) || !root.equals(requested)
                    || !Files.isDirectory(root)) throw denied();
            return root;
        } catch (IOException | InvalidPathException error) {
            throw denied();
        }
    }

    private static ResponseStatusException denied() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Choose a real project directory inside the approved workspace parent");
    }

    private Summary summary(ConnectedProject row) {
        return new Summary(row.id, row.name, row.root, row.files, row.classes, row.methods, row.failedFiles);
    }
}
