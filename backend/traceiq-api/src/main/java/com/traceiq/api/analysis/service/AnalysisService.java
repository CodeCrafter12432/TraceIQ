package com.traceiq.api.analysis.service;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.traceiq.api.analysis.dto.AnalysisRequest;
import com.traceiq.api.analysis.dto.AnalysisResponse;
import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.analysis.entity.AnalysisStatus;
import com.traceiq.api.analysis.repository.AnalysisRepository;
import com.traceiq.api.kafka.event.AnalysisRequestedEvent;
import com.traceiq.api.kafka.producer.AnalysisProducer;
import com.traceiq.api.user.entity.User;
import com.traceiq.api.user.repository.UserRepository;

@Service
public class AnalysisService {

    private final AnalysisRepository analysisRepository;
    private final UserRepository userRepository;
    private final AnalysisProducer analysisProducer;

    public AnalysisService(
            AnalysisRepository analysisRepository,
            UserRepository userRepository,
            AnalysisProducer analysisProducer) {

        this.analysisRepository = analysisRepository;
        this.userRepository = userRepository;
        this.analysisProducer = analysisProducer;
    }

    public AnalysisResponse analyze(
            AnalysisRequest request) {

        User user = getCurrentUser();

        Analysis analysis = new Analysis();

        analysis.setUser(user);
        analysis.setMethod(request.getMethod());
        analysis.setUrl(request.getUrl());
        analysis.setStatusCode(request.getStatusCode());
        analysis.setRequestBody(request.getRequestBody());
        analysis.setResponseBody(request.getResponseBody());

        analysis.setStatus(AnalysisStatus.PENDING);
        analysis.setCreatedAt(LocalDateTime.now());

        Analysis savedAnalysis =
                analysisRepository.save(analysis);

        AnalysisRequestedEvent event =
                new AnalysisRequestedEvent(
                        savedAnalysis.getId()
                );

        analysisProducer.sendAnalysisRequest(event);

        return mapToResponse(savedAnalysis);
    }

    public Page<AnalysisResponse> getMyAnalyses(
            int page,
            int size) {

        User user = getCurrentUser();

        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be greater than or equal to 0"
            );
        }

        if (size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and 100"
            );
        }

        Pageable pageable =
                PageRequest.of(
                        page,
                        size,
                        Sort.by(
                                Sort.Direction.DESC,
                                "createdAt"
                        )
                );

        return analysisRepository
                .findByUser(user, pageable)
                .map(this::mapToResponse);
    }

    public AnalysisResponse getAnalysisById(
            Long id) {

        User user = getCurrentUser();

        Analysis analysis =
                analysisRepository.findById(id)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Analysis not found"
                                ));

        verifyOwnership(analysis, user);

        return mapToResponse(analysis);
    }

    public void deleteAnalysis(Long id) {

        User user = getCurrentUser();

        Analysis analysis =
                analysisRepository.findById(id)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Analysis not found"
                                ));

        verifyOwnership(analysis, user);

        analysisRepository.delete(analysis);
    }

    private User getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        String email = authentication.getName();

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "User not found"
                        ));
    }

    private void verifyOwnership(
            Analysis analysis,
            User user) {

        if (!analysis.getUser().getId()
                .equals(user.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to access this analysis"
            );
        }
    }

    private AnalysisResponse mapToResponse(
            Analysis analysis) {

        AnalysisResponse response =
                new AnalysisResponse();

        response.setId(analysis.getId());

        response.setMethod(
                analysis.getMethod()
        );

        response.setUrl(
                analysis.getUrl()
        );

        response.setStatusCode(
                analysis.getStatusCode()
        );

        response.setErrorType(
                analysis.getErrorType()
        );

        response.setSummary(
                analysis.getSummary()
        );

        response.setPossibleCause(
                analysis.getPossibleCause()
        );

        response.setSuggestedFix(
                analysis.getSuggestedFix()
        );

        response.setSeverity(
                analysis.getSeverity()
        );

        response.setStatus(
                analysis.getStatus()
        );

        response.setCreatedAt(
                analysis.getCreatedAt()
        );

        return response;
    }
}