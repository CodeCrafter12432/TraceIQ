
package com.traceiq.api.investigation.model;

public record LogStackFrame(
        String className,
        String methodName,
        String fileName,
        int lineNumber
) {
}
