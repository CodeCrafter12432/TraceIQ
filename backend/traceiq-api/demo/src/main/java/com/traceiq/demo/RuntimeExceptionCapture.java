package com.traceiq.demo;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.handler.AbstractHandlerExceptionResolver;

@Configuration
public class RuntimeExceptionCapture extends AbstractHandlerExceptionResolver {
    private static final Logger LOG = LoggerFactory.getLogger(RuntimeExceptionCapture.class);
    private static final int MAX_TRACE = 175_000;
    private final ThreadPoolExecutor queue = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(32), (task, executor) -> LOG.warn("Diagnostic queue is full"));
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper mapper;
    private final String token;
    private final String application;
    private final String version;
    private final URI destination;

    public RuntimeExceptionCapture(ObjectMapper mapper,
            @Value("${traceiq.capture.token:}") String token,
            @Value("${traceiq.capture.version:}") String version,
            @Value("${traceiq.capture.url}") URI destination,
            @Value("${spring.application.name}") String application) {
        this.mapper = mapper;
        this.token = token;
        this.version = version.isBlank() ? null : version;
        this.destination = destination;
        this.application = application;
        setOrder(-1);
    }

    @Override
    protected ModelAndView doResolveException(HttpServletRequest request, HttpServletResponse response,
                                               Object handler, Exception exception) {
        Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (token.isBlank() || route == null || !route.toString().startsWith("/faults/")
                || !(exception instanceof RuntimeException)) {
            return null;
        }
        try {
            // The synthetic faults have no exception handler and resolve to HTTP 500.
            UUID correlation = UUID.randomUUID();
            String message = "/ by zero".equals(exception.getMessage()) ? exception.getMessage() : null;
            Event event = new Event(application, route.toString(), request.getMethod(), 500,
                    exception.getClass().getName(), message, structuralTrace(exception), Instant.now(),
                    correlation, version);
            queue.execute(() -> send(event));
            response.setHeader("X-Correlation-ID", correlation.toString());
        } catch (RuntimeException failure) {
            LOG.warn("Could not enqueue diagnostic event");
        }
        return null;
    }

    private static String structuralTrace(Throwable exception) {
        StringBuilder trace = new StringBuilder();
        var visited = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
        appendTrace(trace, exception, "", "", visited, 0);
        return trace.toString();
    }

    private static void appendTrace(StringBuilder trace, Throwable error, String indent, String label,
                                    java.util.Set<Throwable> visited, int depth) {
        if (error == null || depth >= 64 || trace.length() >= MAX_TRACE || !visited.add(error)) return;
        trace.append(indent).append(label).append(error.getClass().getName()).append('\n');
        for (StackTraceElement frame : error.getStackTrace()) {
            String line = indent + "\tat " + frame + "\n";
            if (trace.length() + line.length() >= MAX_TRACE) return;
            trace.append(line);
        }
        for (Throwable suppressed : error.getSuppressed()) {
            appendTrace(trace, suppressed, indent + "\t", "Suppressed: ", visited, depth + 1);
        }
        appendTrace(trace, error.getCause(), indent, "Caused by: ", visited, depth + 1);
    }

    private void send(Event event) {
        try {
            var request = HttpRequest.newBuilder(destination).timeout(Duration.ofSeconds(5))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(event))).build();
            var result = client.send(request, HttpResponse.BodyHandlers.discarding());
            if (result.statusCode() != 202) LOG.warn("Diagnostic submission returned HTTP {}", result.statusCode());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception failure) {
            LOG.warn("Diagnostic submission failed ({})", failure.getClass().getSimpleName());
        }
    }

    @PreDestroy
    void stop() {
        queue.shutdownNow();
    }

    private record Event(String application, String endpoint, String method, int status, String exceptionType,
                         String message, String stackTrace, Instant timestamp, UUID correlationId, String version) {}
}
