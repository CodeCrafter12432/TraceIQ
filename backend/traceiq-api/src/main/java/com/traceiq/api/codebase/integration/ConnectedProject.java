package com.traceiq.api.codebase.integration;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "connected_projects")
public class ConnectedProject {
    @Id UUID id;
    @Column(nullable = false) String owner;
    @Column(nullable = false) String name;
    @Column(nullable = false, length = 1024) String root;
    int files;
    int classes;
    int methods;
    int failedFiles;

    protected ConnectedProject() {}

    ConnectedProject(String owner, String name, String root) {
        this.id = UUID.randomUUID();
        this.owner = owner;
        this.name = name;
        this.root = root;
    }
}
