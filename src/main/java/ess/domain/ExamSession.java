package ess.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ExamSession {

    private final String courseCode;
    private final Slot slot;
    private final Map<String, Integer> classroomAllocations;
    private final int totalStudents;

    public ExamSession(String courseCode, Slot slot, Map<String, Integer> classroomAllocations, int totalStudents) {
        this.courseCode = Objects.requireNonNull(courseCode, "courseCode");
        this.slot = Objects.requireNonNull(slot, "slot");
        this.classroomAllocations = classroomAllocations == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(classroomAllocations);
        this.totalStudents = totalStudents;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public Slot getSlot() {
        return slot;
    }

    public Map<String, Integer> getClassroomAllocations() {
        return Collections.unmodifiableMap(classroomAllocations);
    }

    public List<String> getClassroomNames() {
        return List.copyOf(classroomAllocations.keySet());
    }

    public boolean isSplitAcrossRooms() {
        return classroomAllocations.size() > 1;
    }

    public int getTotalStudents() {
        return totalStudents;
    }
}
