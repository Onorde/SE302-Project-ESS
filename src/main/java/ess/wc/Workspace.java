package ess.wc;

import java.util.*;


public record Workspace(Map<String, Integer> rooms,
                        Map<String, List<String>> attendance,
                        List<String> courseIds,
                        List<String> studentIds,
                        String classroomFile,
                        String attendanceFile,
                        PeriodSettings period,
                        ScheduleResult result)
{

    public Workspace
    {
        rooms = Collections.unmodifiableMap(new LinkedHashMap<>(rooms));

        Map<String, List<String>> copy = new LinkedHashMap<>();
        attendance.forEach((course, students) -> copy.put(course, List.copyOf(students)));
        attendance = Collections.unmodifiableMap(copy);

        courseIds = List.copyOf(courseIds);
        studentIds = List.copyOf(studentIds);
    }

    public static Workspace empty()
    {
        return new Workspace(Map.of(), Map.of(), List.of(), List.of(), null, null, PeriodSettings.defaults(), null);
    }

    public Workspace withRooms(Map<String, Integer> newRooms, String fileName)
    {
        return new Workspace(newRooms, attendance, courseIds, studentIds, fileName, attendanceFile, period, result);
    }

    public Workspace withAttendance(Map<String, List<String>> newAttendance, String fileName)
    {
        return new Workspace(rooms, newAttendance, courseIds, studentIds, classroomFile, fileName, period, result);
    }

    public Workspace withCourseIds(List<String> ids)
    {
        return new Workspace(rooms, attendance, ids, studentIds, classroomFile, attendanceFile, period, result);
    }

    public Workspace withStudentIds(List<String> ids)
    {
        return new Workspace(rooms, attendance, courseIds, ids, classroomFile, attendanceFile, period, result);
    }

    public Workspace withPeriod(PeriodSettings newPeriod)
    {
        return new Workspace(rooms, attendance, courseIds, studentIds, classroomFile, attendanceFile, newPeriod, result);
    }

    public Workspace withResult(ScheduleResult newResult)
    {
        return new Workspace(rooms, attendance, courseIds, studentIds, classroomFile, attendanceFile, period, newResult);
    }

    public boolean hasInputs()
    {
        return !rooms.isEmpty() && !attendance.isEmpty();
    }

    public List<String> enrolledStudents()
    {
        List<String> all = new ArrayList<>(attendance.values().stream().flatMap(List::stream).distinct().toList());
        Collections.sort(all);
        return all;
    }
}
