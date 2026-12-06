
package com.traceiq.api.investigation.parser;

import com.traceiq.api.investigation.model.LogStackFrame;
import com.traceiq.api.investigation.model.ParsedLog;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class LogParser {

    private static final Pattern EXCEPTION_PATTERN =
            Pattern.compile(
                    "\\b([\\w.$]*(?:Exception|Error))\\b"
                    + "(?::\\s*([^\\r\\n]*))?"
            );

    private static final Pattern STACK_FRAME_PATTERN =
            Pattern.compile(
                    "\\bat\\s+(?:[\\w.$@/-]+/)?([\\w.$]+)"
                    + "\\.([\\w$<>]+)"
                    + "\\((?:([^():]+\\.java)(?::(\\d{1,9}))?|Unknown Source|Native Method)\\)"
            );

    public ParsedLog parse(String logs) {

        if (logs == null || logs.isBlank()) {
            throw new IllegalArgumentException(
                    "Logs must not be empty"
            );
        }

        String exceptionType = "UNKNOWN";
        String exceptionMessage = "";

        Matcher exceptionMatcher =
                EXCEPTION_PATTERN.matcher(logs);

        if (exceptionMatcher.find()) {

            exceptionType =
                    exceptionMatcher.group(1);

            exceptionMessage =
                    exceptionMatcher.group(2) == null
                            ? ""
                            : exceptionMatcher.group(2);
        }

        List<LogStackFrame> stackFrames =
                new ArrayList<>();

        Matcher frameMatcher =
                STACK_FRAME_PATTERN.matcher(logs);

        while (frameMatcher.find()) {

            LogStackFrame frame = new LogStackFrame(
                    frameMatcher.group(1),
                    frameMatcher.group(2),
                    frameMatcher.group(3),
                    frameMatcher.group(4) == null ? -1 : Integer.parseInt(frameMatcher.group(4))
            );

            stackFrames.add(frame);
        }

        return new ParsedLog(
                exceptionType,
                exceptionMessage,
                List.copyOf(stackFrames)
        );
    }
}
