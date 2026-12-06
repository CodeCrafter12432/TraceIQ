package com.traceiq.api.investigation.model;

import java.util.List;

public record SourceMatch(
        String className,
        String methodName,
        String filePath,
        int lineNumber,
        int methodStartLine,
        int methodEndLine,
        String failingLine,
        String methodSource,
        List<String> methodCalls,
        String matchStatus
) {
}