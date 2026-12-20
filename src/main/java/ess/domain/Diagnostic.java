package ess.domain;

import java.util.Objects;

public class Diagnostic {

    public enum Severity {
        INFO,
        WARNING,
        ERROR
    }

    private final Severity severity;
    private final String code;
    private final String message;
    private final String courseCode;

    public Diagnostic(Severity severity, String code, String message, String courseCode) {
        this.severity = Objects.requireNonNull(severity, "severity");
        this.code = code == null ? "" : code;
        this.message = Objects.requireNonNull(message, "message");
        this.courseCode = courseCode;
    }

    public static Diagnostic error(String code, String message, String courseCode) {
        return new Diagnostic(Severity.ERROR, code, message, courseCode);
    }

    public static Diagnostic warning(String code, String message, String courseCode) {
        return new Diagnostic(Severity.WARNING, code, message, courseCode);
    }

    public Severity getSeverity() { return severity; }
    public String getCode() { return code; }
    public String getMessage() { return message; }
    public String getCourseCode() { return courseCode; }

    @Override
    public String toString() {
        if (courseCode != null && !courseCode.isBlank()) {
            return "[" + severity + "] " + courseCode + ": " + message;
        }
        return "[" + severity + "] " + message;
    }
}
