package ess.domain;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

public class Student {

    private final String id;
    private final Set<String> courseCodes;

    public Student(String id) {
        this(id, Set.of());
    }

    public Student(String id, Set<String> courseCodes) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Student ID cannot be blank.");
        }
        this.id = id.trim();
        this.courseCodes = courseCodes == null
                ? new LinkedHashSet<>()
                : new LinkedHashSet<>(courseCodes);
    }

    public String getId() {
        return id;
    }

    public Set<String> getCourseCodes() {
        return Collections.unmodifiableSet(courseCodes);
    }

    public void addCourse(String courseCode) {
        if (courseCode != null && !courseCode.isBlank()) {
            courseCodes.add(courseCode.trim());
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Student other)) return false;
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
