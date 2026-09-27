package com.traceiq.api.analysis.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.user.entity.User;

public interface AnalysisRepository extends JpaRepository<Analysis, Long> {

    List<Analysis> findByUserOrderByCreatedAtDesc(User user);
}