package ess.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Dataset {

    private final Map<String, Classroom> classrooms = new LinkedHashMap<>();
    private final Map<String, Course> courses = new LinkedHashMap<>();
    private final Map<String, Student> students = new LinkedHashMap<>();
    private final Set<String> declaredCourseIds = new LinkedHashSet<>();
    private final Set<String> declaredStudentIds = new LinkedHashSet<>();

    public static Dataset fromMaps(Map<String, Integer> roomCapacities,
                                   Map<String, List<String>> attendanceLists,
                                   List<String> courseIds,
                                   List<String> studentIds) {
        Dataset dataset = new Dataset();
        if (roomCapacities != null) {
            roomCapacities.forEach((name, cap) -> dataset.classrooms.put(name, new Classroom(name, cap)));
        }
        if (attendanceLists != null) {
            attendanceLists.forEach((courseCode, stds) -> {
                Set<String> uniqueStudents = new LinkedHashSet<>(stds);
                dataset.courses.put(courseCode, new Course(courseCode, uniqueStudents));
                for (String stdId : uniqueStudents) {
                    Student student = dataset.students.computeIfAbsent(stdId, Student::new);
                    student.addCourse(courseCode);
                }
            });
        }
        if (courseIds != null) {
            dataset.declaredCourseIds.addAll(courseIds);
        }
        if (studentIds != null) {
            dataset.declaredStudentIds.addAll(studentIds);
        }
        return dataset;
    }

    public Map<String, Integer> toClassroomCapacitiesMap() {
        Map<String, Integer> map = new LinkedHashMap<>();
        classrooms.forEach((k, v) -> map.put(k, v.getCapacity()));
        return map;
    }

    public Map<String, List<String>> toAttendanceMap() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        courses.forEach((k, v) -> map.put(k, List.copyOf(v.getStudentIds())));
        return map;
    }

    public Map<String, Classroom> getClassrooms() { return Collections.unmodifiableMap(classrooms); }
    public Map<String, Course> getCourses() { return Collections.unmodifiableMap(courses); }
    public Map<String, Student> getStudents() { return Collections.unmodifiableMap(students); }
    public Set<String> getDeclaredCourseIds() { return Collections.unmodifiableSet(declaredCourseIds); }
    public Set<String> getDeclaredStudentIds() { return Collections.unmodifiableSet(declaredStudentIds); }
}
