package com.traceiq.api.analysis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.server.ResponseStatusException;

import com.traceiq.api.analysis.dto.AnalysisRequest;
import com.traceiq.api.analysis.dto.AnalysisResponse;
import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.analysis.entity.AnalysisStatus;
import com.traceiq.api.analysis.repository.AnalysisRepository;
import com.traceiq.api.kafka.producer.AnalysisProducer;
import com.traceiq.api.user.entity.User;
import com.traceiq.api.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AnalysisServiceTest {

    @Mock
    private AnalysisRepository analysisRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AnalysisProducer analysisProducer;

    @InjectMocks
    private AnalysisService analysisService;

    private User currentUser;

    @BeforeEach
void setUp() {

    currentUser = org.mockito.Mockito.mock(User.class);

    org.mockito.Mockito.lenient()
            .when(currentUser.getId())
            .thenReturn(1L);

    SecurityContextHolder.getContext()
            .setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(
                            "alice@gmail.com",
                            null,
                            List.of()
                    )
            );

    when(userRepository.findByEmail("alice@gmail.com"))
            .thenReturn(Optional.of(currentUser));
}
    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void userShouldBeAbleToCreateAnalysis() {

        AnalysisRequest request =
                new AnalysisRequest();

        request.setMethod("GET");

        request.setUrl(
                "https://api.example.com/orders/789"
        );

        request.setStatusCode(500);

        request.setResponseBody(
                "NullPointerException"
        );

        request.setRequestBody(null);

        when(analysisRepository.save(any(Analysis.class)))
                .thenAnswer(invocation -> {

                    Analysis analysis =
                            invocation.getArgument(0);

                    analysis.setId(16L);

                    return analysis;
                });

        AnalysisResponse response =
                analysisService.analyze(request);

        assertEquals(
                16L,
                response.getId()
        );

        assertEquals(
                "GET",
                response.getMethod()
        );

        assertEquals(
                500,
                response.getStatusCode()
        );

        assertEquals(
                AnalysisStatus.PENDING,
                response.getStatus()
        );

        verify(analysisRepository)
                .save(any(Analysis.class));

        verify(analysisProducer)
                .sendAnalysisRequest(any());
    }

    @Test
    void userShouldBeAbleToGetOwnAnalysis() {

        Analysis analysis =
                createAnalysis(
                        10L,
                        currentUser
                );

        when(analysisRepository.findById(10L))
                .thenReturn(Optional.of(analysis));

        AnalysisResponse response =
                analysisService.getAnalysisById(10L);

        assertEquals(
                10L,
                response.getId()
        );

        assertEquals(
                "GET",
                response.getMethod()
        );

        assertEquals(
                500,
                response.getStatusCode()
        );
    }

    @Test
    void userShouldNotBeAbleToGetAnotherUsersAnalysis() {

        User anotherUser =
                org.mockito.Mockito.mock(User.class);

        when(anotherUser.getId())
                .thenReturn(2L);

        Analysis analysis =
                createAnalysis(
                        20L,
                        anotherUser
                );

        when(analysisRepository.findById(20L))
                .thenReturn(Optional.of(analysis));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> analysisService
                                .getAnalysisById(20L)
                );

        assertEquals(
                403,
                exception.getStatusCode().value()
        );
    }

    @Test
    void shouldReturn404WhenAnalysisDoesNotExist() {

        when(analysisRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> analysisService
                                .getAnalysisById(999L)
                );

        assertEquals(
                404,
                exception.getStatusCode().value()
        );
    }

    @Test
    void userShouldBeAbleToDeleteOwnAnalysis() {

        Analysis analysis =
                createAnalysis(
                        30L,
                        currentUser
                );

        when(analysisRepository.findById(30L))
                .thenReturn(Optional.of(analysis));

        analysisService.deleteAnalysis(30L);

        verify(analysisRepository)
                .delete(analysis);
    }

    @Test
    void userShouldNotBeAbleToDeleteAnotherUsersAnalysis() {

        User anotherUser =
                org.mockito.Mockito.mock(User.class);

        when(anotherUser.getId())
                .thenReturn(2L);

        Analysis analysis =
                createAnalysis(
                        40L,
                        anotherUser
                );

        when(analysisRepository.findById(40L))
                .thenReturn(Optional.of(analysis));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> analysisService
                                .deleteAnalysis(40L)
                );

        assertEquals(
                403,
                exception.getStatusCode().value()
        );
    }

    @Test
    void shouldRejectInvalidPagination() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> analysisService
                                .getMyAnalyses(0, 101)
                );

        assertEquals(
                400,
                exception.getStatusCode().value()
        );
    }

    @Test
    void shouldReturnMyAnalysesWithPagination() {

        Analysis analysis =
                createAnalysis(
                        50L,
                        currentUser
                );

        when(analysisRepository.findByUser(
                any(User.class),
                any(Pageable.class)
        )).thenReturn(
                new PageImpl<>(
                        List.of(analysis)
                )
        );

        var result =
                analysisService.getMyAnalyses(
                        0,
                        10
                );

        assertEquals(
                1,
                result.getTotalElements()
        );

        assertEquals(
                50L,
                result.getContent()
                        .get(0)
                        .getId()
        );
    }

    private Analysis createAnalysis(
            Long id,
            User user) {

        Analysis analysis =
                new Analysis();

        analysis.setId(id);
        analysis.setUser(user);
        analysis.setMethod("GET");

        analysis.setUrl(
                "https://api.example.com/test"
        );

        analysis.setStatusCode(500);

        analysis.setResponseBody(
                "Internal Server Error"
        );

        analysis.setStatus(
                AnalysisStatus.PENDING
        );

        return analysis;
    }
}