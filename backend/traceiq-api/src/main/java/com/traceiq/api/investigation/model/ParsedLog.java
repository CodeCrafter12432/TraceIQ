
package com.traceiq.api.investigation.model;

import java.util.List;

public record ParsedLog(
        String exceptionType,
        String exceptionMessage,
        List<LogStackFrame> stackFrames
) {
}
