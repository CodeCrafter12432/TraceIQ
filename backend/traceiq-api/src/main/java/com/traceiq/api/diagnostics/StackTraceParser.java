package com.traceiq.api.diagnostics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

public final class StackTraceParser {
    private static final Pattern FRAME = Pattern.compile(
            "\\s*at (?:[\\w.$@/-]+/)?([\\w.$]+)\\.([\\w$<>]+)\\((?:([\\w$]+\\.java)(?::([0-9]{1,9}))?|Unknown Source|Native Method)\\)");
    private static final Pattern EXCEPTION = Pattern.compile(
            "\\s*(?:(Caused by: |Suppressed: ))?([\\w.$]+)(?::.*)?");
    private static final Pattern ELISION = Pattern.compile("\\s*\\.\\.\\. \\d+ more");

    private StackTraceParser() {}

    public record Frame(String className, String method, String file, Integer line, int causeDepth) {}

    public static List<Frame> frames(String trace) {
        List<Frame> frames = new ArrayList<>();
        int depth = 0;
        boolean suppressed = false;
        for (String line : trace.split("\\R")) {
            if (line.startsWith("Caused by: ")) {
                depth++;
                suppressed = false;
            } else if (line.stripLeading().startsWith("Suppressed: ")) {
                suppressed = true;
            }
            var match = FRAME.matcher(line);
            if (!suppressed && match.matches()) {
                Integer number = match.group(4) == null ? null : Integer.valueOf(match.group(4));
                frames.add(new Frame(match.group(1), match.group(2), match.group(3), number, depth));
            }
        }
        return List.copyOf(frames);
    }

    public static List<Frame> applicationFrames(String trace, String packagePrefix) {
        return frames(trace).stream()
                .filter(frame -> frame.className().startsWith(packagePrefix + "."))
                .sorted(Comparator.comparingInt(Frame::causeDepth).reversed())
                .toList();
    }

    public static String sanitize(String trace) {
        StringBuilder result = new StringBuilder();
        for (String line : trace.split("\\R")) {
            var exception = EXCEPTION.matcher(line);
            if (FRAME.matcher(line).matches() || ELISION.matcher(line).matches()) {
                result.append(line).append('\n');
            } else if (exception.matches() && (exception.group(1) != null || result.isEmpty())) {
                int messageStart = exception.start(2);
                result.append(line, 0, messageStart).append(exception.group(2)).append('\n');
            }
        }
        return result.toString();
    }
}
