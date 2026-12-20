package ess.domain;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

public class Course {

    private final String code;
    private final Set<String> studentIds;

    public Course(String code, Set<String> studentIds) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Course code cannot be blank.");
        }
        this.code = code.trim();
        this.studentIds = studentIds == null
                ? new LinkedHashSet<>()
                : new LinkedHashSet<>(studentIds);
    }

    public String getCode() {
        return code;
    }

    public Set<String> getStudentIds() {
        return Collections.unmodifiableSet(studentIds);
    }

    public int getStudentCount() {
        return studentIds.size();
    }

    public boolean hasStudent(String studentId) {
        return studentIds.contains(studentId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Course other)) return false;
        return code.equals(other.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
