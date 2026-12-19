package com.traceiq.api.investigation;

import com.traceiq.api.investigation.model.ParsedLog;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Interprets runtime log conventions for V3 without changing the shared log parser. */
final class InvestigationRuntimeEvidence {
    private static final Pattern RESOLVED = Pattern.compile(
            "(?m)\\bResolved \\[([\\w.$]+(?:Exception|Error))(?:: ([^\\r\\n]*))?\\]\\s*$");
    private static final Pattern JDBC_EXCEPTION = Pattern.compile(
            "(?m)^\\s*(?:Caused by: )?([\\w.$]+\\.(?:JDBCConnectionException|PSQLException|"
                    + "SQLNonTransientConnectionException|SQLTransientConnectionException)):");
    private static final Pattern SQL_STATE = Pattern.compile("(?i)\\bSQL\\s*State:\\s*([A-Z0-9]{5})\\b");
    private static final Pattern CONNECTION_REFUSED = Pattern.compile("(?i)\\bconnection[^\\r\\n]{0,180}\\brefused\\b");
    private static final Pattern STATUS_REASON = Pattern.compile("^(\\d{3}) [A-Z_]+ \"([^\\r\\n]+)\"$");

    private InvestigationRuntimeEvidence() {}

    enum Kind { UNIQUE_CONSTRAINT, CONNECTION_REFUSAL, HANDLED_REJECTION }

    record Observation(Kind kind, String exceptionType, String message, String cause, String support,
                       String confidence, String missing) {}

    static Optional<Observation> interpret(String logs, Integer httpStatus) {
        if (logs == null || logs.isBlank()) return Optional.empty();
        var resolved = RESOLVED.matcher(logs).results()
                .map(match -> new ParsedLog(match.group(1), match.group(2) == null ? "" : match.group(2), List.of()))
                .distinct().limit(2).toList();
        if (resolved.size() > 1) return Optional.empty();
        var states = SQL_STATE.matcher(logs).results().map(match -> match.group(1).toUpperCase(Locale.ROOT))
                .distinct().limit(2).toList();
        String lower = logs.toLowerCase(Locale.ROOT);
        if (states.equals(List.of("23505")) && lower.contains("duplicate key value violates unique constraint")) {
            var type = resolved.isEmpty() ? "UNKNOWN" : resolved.getFirst().exceptionType();
            return Optional.of(new Observation(Kind.UNIQUE_CONSTRAINT, type, "",
                    "The database rejected a duplicate value for a unique constraint.",
                    "SQLSTATE 23505 and the database's duplicate-key message agree.", "HIGH",
                    "A matching application stack frame and the API contract are needed to identify the source and decide whether the response is expected."));
        }
        var jdbc = JDBC_EXCEPTION.matcher(logs);
        if (states.size() == 1 && states.getFirst().startsWith("08")
                && CONNECTION_REFUSED.matcher(logs).find() && jdbc.find()) {
            return Optional.of(new Observation(Kind.CONNECTION_REFUSAL, jdbc.group(1), "",
                    "The JDBC driver could not connect because the database endpoint refused the connection.",
                    "A JDBC exception, a connection-refused message, and SQLSTATE " + states.getFirst() + " agree.",
                    "HIGH", "Verify which database endpoint the application uses and whether PostgreSQL is listening there."));
        }
        if (httpStatus != null && httpStatus >= 400 && httpStatus < 500 && resolved.size() == 1) {
            var rejection = resolved.getFirst();
            String message = rejection.exceptionMessage();
            var statusReason = STATUS_REASON.matcher(message);
            if ("org.springframework.web.server.ResponseStatusException".equals(rejection.exceptionType())
                    && statusReason.matches()) {
                if (Integer.parseInt(statusReason.group(1)) != httpStatus) return Optional.empty();
                message = statusReason.group(2);
            }
            String detail = message.isBlank() ? "" : " The recorded rejection reason was: " + message + ".";
            return Optional.of(new Observation(Kind.HANDLED_REJECTION, rejection.exceptionType(), message,
                    "The application handled an exception and returned a client-error response." + detail + " "
                            + "The evidence does not establish whether that rejection matches the business contract.",
                    rejection.exceptionType() + " was resolved by the web framework. HTTP " + httpStatus + "." + detail,
                    "MEDIUM", "Provide the expected business behavior and a matching application stack frame or runtime values."));
        }
        return Optional.empty();
    }
}
