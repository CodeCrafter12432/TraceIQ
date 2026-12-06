package com.traceiq.api.investigation;

import com.traceiq.api.codebase.model.RepositoryIndex;
import com.traceiq.api.investigation.model.ParsedLog;
import com.traceiq.api.investigation.model.SourceMatch;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class SourceMapper {
    public List<SourceMatch> map(RepositoryIndex index, ParsedLog log, String deployedVersion,
                                 String indexedVersion) {
        String versionStatus = indexedVersion == null || indexedVersion.isBlank()
                || deployedVersion == null || deployedVersion.isBlank()
                ? "SOURCE_VERSION_UNKNOWN" : indexedVersion.equals(deployedVersion)
                ? "VERSION_LABEL_MATCHED" : "SOURCE_VERSION_MISMATCH";
        Path root = Path.of(index.projectRoot());
        List<SourceMatch> matches = new ArrayList<>();

        for (var frame : log.stackFrames().stream().limit(100).toList()) {
            var files = index.classes().getOrDefault(frame.className(), List.of());
            boolean duplicateClass = files.stream().map(f -> f.filePath()).distinct().count() > 1;
            for (var file : files.stream().distinct().toList()) {
                Path path = Path.of(file.filePath()).normalize();
                if (!path.startsWith(root) || (frame.fileName() != null
                        && !path.getFileName().toString().equals(frame.fileName()))) {
                    continue;
                }
                String simpleName = frame.className().substring(frame.className().lastIndexOf('.') + 1);
                var methods = file.methods().stream().filter(method -> method.className().equals(simpleName)
                        && method.methodName().equals(frame.methodName())).toList();
                var containing = methods.stream().filter(method -> frame.lineNumber() > 0
                        && frame.lineNumber() >= method.startLine() && frame.lineNumber() <= method.endLine()).toList();
                for (var method : containing.isEmpty() ? methods : containing) {
                    var lines = method.sourceCode().lines().toList();
                    int offset = frame.lineNumber() - method.startLine();
                    String original = offset >= 0 && offset < lines.size() ? lines.get(offset) : null;
                    String status = duplicateClass || containing.size() > 1 || (containing.isEmpty() && methods.size() > 1)
                            ? "AMBIGUOUS_SOURCE" : original == null ? "METHOD_CANDIDATE" : versionStatus;
                    if ("SOURCE_VERSION_MISMATCH".equals(versionStatus)) status = versionStatus;
                    matches.add(new SourceMatch(frame.className(), frame.methodName(),
                            root.relativize(path).toString().replace('\\', '/'),
                            frame.lineNumber(), method.startLine(), method.endLine(), original,
                            method.sourceCode(), method.methodCalls(), status));
                    if (matches.size() == 24) return List.copyOf(matches);
                }
            }
        }
        return List.copyOf(matches);
    }
}
