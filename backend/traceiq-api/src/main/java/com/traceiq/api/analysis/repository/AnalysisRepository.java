package com.traceiq.api.analysis.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import com.traceiq.api.analysis.entity.AnalysisStatus;
import java.util.Optional;

import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.user.entity.User;

public interface AnalysisRepository
        extends JpaRepository<Analysis, Long> {
    Page<Analysis> findByUserAndDiagnosticEventIsNotNull(User user, Pageable pageable);
    Page<Analysis> findByUserAndInvestigationInputIsNotNull(User user, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Optional<Analysis> findWithUserById(Long id);

    @Transactional
    @Modifying
    @Query("update Analysis a set a.status = :failed where a.id = :id and a.status = :pending")
    int failPending(Long id, AnalysisStatus pending, AnalysisStatus failed);


    Page<Analysis> findByUser(
            User user,
            Pageable pageable
    );
}
