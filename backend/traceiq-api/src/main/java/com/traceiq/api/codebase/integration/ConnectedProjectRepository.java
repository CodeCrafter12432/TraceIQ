package com.traceiq.api.codebase.integration;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ConnectedProjectRepository extends JpaRepository<ConnectedProject, UUID> {
    List<ConnectedProject> findByOwnerOrderByName(String owner);
    Optional<ConnectedProject> findByIdAndOwner(UUID id, String owner);
    Optional<ConnectedProject> findByOwnerAndRoot(String owner, String root);
}
