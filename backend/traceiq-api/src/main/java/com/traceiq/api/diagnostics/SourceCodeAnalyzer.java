package com.traceiq.api.diagnostics;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Pattern;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SourceCodeAnalyzer {
    private static final long MAX_SOURCE_BYTES = 200_000;
    private static final Pattern SENSITIVE_SOURCE = Pattern.compile(
            "(?i)(?:password|passwd|api[_-]?key|secret|token|authorization)\\w*\\s*=\\s*\""
            + "|-----BEGIN .*PRIVATE KEY-----|eyJ[\\w-]+\\.[\\w-]+\\.[\\w-]+");
    private final String root;
    private final String application;
    private final String packagePrefix;
    private final String version;
    private final String owner;

    public SourceCodeAnalyzer(
            @Value("${traceiq.diagnostics.source-root:}") String root,
            @Value("${traceiq.diagnostics.application:traceiq-demo}") String application,
            @Value("${traceiq.diagnostics.source-package:com.traceiq.demo}") String packagePrefix,
            @Value("${traceiq.diagnostics.source-version:}") String version,
            @Value("${traceiq.diagnostics.source-owner:}") String owner) {
        this.root = root;
        this.application = application;
        this.packagePrefix = packagePrefix;
        this.version = version;
        this.owner = owner;
    }

    public record Location(String file, String className, String method, int line, int causeDepth,
                           int contextStart, String context, String originalCode) {}

    public Optional<Location> locate(DiagnosticEvent event, String requestingOwner) {
        if (root.isBlank() || owner.isBlank() || !owner.equals(requestingOwner)
                || !application.equals(event.application()) || version.isBlank()
                || !version.equals(event.version())) {
            return Optional.empty();
        }
        try {
            Path authorizedRoot = Path.of(root).toRealPath();
            return StackTraceParser.applicationFrames(event.stackTrace(), packagePrefix).stream()
                    .map(frame -> locateFrame(authorizedRoot, frame))
                    .flatMap(Optional::stream)
                    .findFirst();
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private Optional<Location> locateFrame(Path root, StackTraceParser.Frame frame) {
        if (frame.line() == null || frame.line() < 1 || frame.file() == null) {
            return Optional.empty();
        }
        String outerClass = frame.className().split("\\$", 2)[0];
        if (!outerClass.matches("[\\w]+(?:\\.[\\w]+)+")) {
            return Optional.empty();
        }
        int separator = outerClass.lastIndexOf('.');
        if (!frame.file().equals(outerClass.substring(separator + 1) + ".java")) {
            return Optional.empty();
        }
        String packageName = outerClass.substring(0, separator);
        String relativeFile = packageName.replace('.', '/') + "/" + frame.file();
        try {
            Path file = root.resolve(relativeFile).toRealPath();
            if (!file.startsWith(root) || !Files.isRegularFile(file) || Files.size(file) > MAX_SOURCE_BYTES) {
                return Optional.empty();
            }
            if (version.matches("sha256-[0-9a-f]{64}") && !version.equals(fingerprint(file))) {
                return Optional.empty();
            }
            var lines = Files.readAllLines(file);
            var declaration = Pattern.compile("^\\s*package\\s+" + Pattern.quote(packageName) + "\\s*;.*");
            if (frame.line() > lines.size() || lines.stream().noneMatch(line -> declaration.matcher(line).matches())) {
                return Optional.empty();
            }
            int start = Math.max(0, frame.line() - 9);
            int end = Math.min(lines.size(), frame.line() + 8);
            String context = String.join("\n", lines.subList(start, end));
            if (context.length() > 6000 || SENSITIVE_SOURCE.matcher(context).find()) {
                return Optional.empty();
            }
            return Optional.of(new Location(relativeFile, frame.className(), frame.method(), frame.line(),
                    frame.causeDepth(), start + 1, context, lines.get(frame.line() - 1)));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private String fingerprint(Path file) throws IOException {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
            return "sha256-" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
    }
}
