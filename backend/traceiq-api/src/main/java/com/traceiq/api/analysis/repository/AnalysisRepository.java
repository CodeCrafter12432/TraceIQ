package com.traceiq.api.analysis.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.user.entity.User;

public interface AnalysisRepository
        extends JpaRepository<Analysis, Long> {

    Page<Analysis> findByUser(
            User user,
            Pageable pageable
    );
}