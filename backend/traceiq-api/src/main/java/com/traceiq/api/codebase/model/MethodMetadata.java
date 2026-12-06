
package com.traceiq.api.codebase.model;

import java.util.List;

public record MethodMetadata(
        String className,
        String methodName,
        String signature,
        String returnType,
        int startLine,
        int endLine,
        List<String> annotations,
        List<String> methodCalls,
        String sourceCode
) {
}
