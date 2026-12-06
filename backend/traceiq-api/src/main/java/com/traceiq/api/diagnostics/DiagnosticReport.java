package com.traceiq.api.diagnostics;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public record DiagnosticReport(
        LocationStatus locationStatus,
        SourceCodeAnalyzer.Location location,
        FixStatus fixStatus,
        Finding finding) {

    private static final Pattern CONTRADICTS_VERIFICATION = Pattern.compile(
            "(?i)\\b(?:evidence|original (?:code|statement)|source(?: code| location)?)\\s+"
            + "(?:is|was|remains|are)\\s+(?:untrusted|unverified|unknown|unavailable|missing|not verified|not available)\\b");
    private static final Pattern SIMPLE_DIVISOR = Pattern.compile("/\\s*([a-zA-Z_$][\\w$]*)\\s*;\\s*$");

    public DiagnosticReport {
        if (locationStatus == LocationStatus.LOCATION_VERIFIED && location != null
                && finding != null && finding.uncertainties() != null) {
            Finding verifiedFinding = finding;
            String uncertainty = Arrays.stream(finding.uncertainties().split("(?<=[.!?])\\s+"))
                    .filter(sentence -> !CONTRADICTS_VERIFICATION.matcher(sentence).find()
                            && !isResolvedQuestion(sentence, location, verifiedFinding))
                    .collect(Collectors.joining(" ")).strip();
            if (!uncertainty.equals(finding.uncertainties())) {
                finding = new Finding(finding.errorType(), finding.severity(), finding.rootCause(),
                        finding.errorExplanation(), finding.originalFaultyCode(), finding.correctedCode(),
                        finding.fixExplanation(), finding.prevention(), finding.evidence(),
                        uncertainty.isEmpty() ? null : uncertainty);
            }
        }
    }

    private static boolean isResolvedQuestion(String sentence, SourceCodeAnalyzer.Location location, Finding finding) {
        String question = sentence.toLowerCase(Locale.ROOT);
        if (DiagnosticValidator.ZERO_DIVISOR_EXPLANATION.equals(finding.errorExplanation())) {
            var divisor = SIMPLE_DIVISOR.matcher(location.originalCode());
            if (divisor.find()) {
                String identifier = divisor.group(1);
                String name = identifier.replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT);
                String subject = "(?:" + Pattern.quote(name) + "|"
                        + Pattern.quote(identifier.toLowerCase(Locale.ROOT)) + ")";
                if (question.matches("(?:was|is) (?:the )?(?:divisor|" + subject + ") zero\\?")) {
                    return true;
                }
                if (question.matches("was (?:the )?" + subject + " initialized to zero\\?")) {
                    Pattern zeroInitializer = Pattern.compile("\\s*(?:final\\s+)?(?:int|long|var)\\s+"
                            + Pattern.quote(identifier) + "\\s*=\\s*0[lL]?\\s*;\\s*");
                    return location.context().lines().limit(location.line() - location.contextStart())
                            .anyMatch(line -> zeroInitializer.matcher(line).matches());
                }
            }
        }
        int previousLine = location.line() - location.contextStart() - 1;
        if (previousLine < 0 || !question.endsWith("?")
                || !(question.contains("intended to handle") || question.contains("expected behavior"))) {
            return false;
        }
        return location.context().lines().skip(previousLine).findFirst().map(String::strip)
                .filter(line -> line.startsWith("// Contract:"))
                .map(line -> line.toLowerCase(Locale.ROOT))
                .filter(contract -> {
                    boolean documentsNull = contract.contains("null") || contract.contains("absent");
                    boolean documentsEmpty = contract.contains("empty")
                            || (question.contains("optional") && contract.contains("present") && contract.contains("otherwise"));
                    return (question.contains("null") && documentsNull) || (question.contains("empty") && documentsEmpty);
                })
                .isPresent();
    }

    public enum LocationStatus { LOCATION_VERIFIED, LOCATION_UNVERIFIED }
    public enum FixStatus { FIX_SUGGESTED, INSUFFICIENT_EVIDENCE }

    public record Finding(String errorType, String severity, String rootCause, String errorExplanation,
                          String originalFaultyCode, String correctedCode, String fixExplanation,
                          String prevention, String evidence, String uncertainties) {}
}
