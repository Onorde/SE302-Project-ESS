package ess.io;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DatasetImporter {

    public ImportResult<Map<String, Integer>> readClassrooms(Path path) throws IOException {
        String fileName = path.getFileName().toString();
        List<String> lines = readLines(path);
        Map<String, Integer> classrooms = new LinkedHashMap<>();
        List<ImportProblem> problems = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int lineNumber = i + 1;
            if (line.isEmpty() || isHeading(line)) {
                continue;
            }

            String[] parts = line.split(";", -1);
            if (parts.length != 2) {
                problems.add(new ImportProblem(fileName, lineNumber, "expected classroom;capacity but found \"" + shorten(line) + "\""));
                continue;
            }

            String name = parts[0].trim();
            String capacityText = parts[1].trim();
            if (name.isEmpty() || hasSeparator(name)) {
                problems.add(new ImportProblem(fileName, lineNumber, "the classroom name is not valid"));
            } else if (!capacityText.matches("\\d+") || capacityText.length() > 9 || Integer.parseInt(capacityText) == 0) {
                problems.add(new ImportProblem(fileName, lineNumber, "the capacity of " + name + " must be a positive whole number"));
            } else if (classrooms.containsKey(name)) {
                problems.add(new ImportProblem(fileName, lineNumber, name + " is written more than once"));
            } else {
                classrooms.put(name, Integer.parseInt(capacityText));
            }
        }

        if (classrooms.isEmpty() && problems.isEmpty()) {
            problems.add(new ImportProblem(fileName, 0, "the file has no classrooms"));
        }
        return new ImportResult<>(classrooms, problems);
    }

    public ImportResult<Map<String, List<String>>> readAttendanceLists(Path path) throws IOException {
        String fileName = path.getFileName().toString();
        List<String> lines = readLines(path);
        Map<String, List<String>> courses = new LinkedHashMap<>();
        List<ImportProblem> problems = new ArrayList<>();
        String course = null;
        int courseLine = 0;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int lineNumber = i + 1;
            if (line.isEmpty() || isHeading(line)) {
                continue;
            }

            if (!line.startsWith("[")) {
                if (course != null) {
                    problems.add(new ImportProblem(fileName, courseLine, "there is no student list for " + course));
                }
                course = line;
                courseLine = lineNumber;
                continue;
            }

            if (course == null) {
                problems.add(new ImportProblem(fileName, lineNumber, "there is no course code above this student list"));
                continue;
            }

            List<String> students = readStudentList(line, course, fileName, lineNumber, problems);
            if (hasSeparator(course)) {
                problems.add(new ImportProblem(fileName, courseLine, "the course code \"" + shorten(course) + "\" is not valid"));
            } else if (courses.containsKey(course)) {
                problems.add(new ImportProblem(fileName, courseLine, course + " is written more than once"));
            } else if (students != null && students.isEmpty()) {
                problems.add(new ImportProblem(fileName, lineNumber, course + " has no students"));
            } else if (students != null) {
                courses.put(course, students);
            }
            course = null;
        }

        if (course != null) {
            problems.add(new ImportProblem(fileName, courseLine, "there is no student list for " + course));
        }
        if (courses.isEmpty() && problems.isEmpty()) {
            problems.add(new ImportProblem(fileName, 0, "the file has no attendance lists"));
        }
        return new ImportResult<>(courses, problems);
    }

    public ImportResult<List<String>> readIdList(Path path) throws IOException {
        String fileName = path.getFileName().toString();
        List<String> lines = readLines(path);
        List<String> ids = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<ImportProblem> problems = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isEmpty() || isHeading(line)) {
                continue;
            }
            if (hasSeparator(line)) {
                problems.add(new ImportProblem(fileName, i + 1, "expected one value but found \"" + shorten(line) + "\""));
            } else if (!seen.add(line)) {
                problems.add(new ImportProblem(fileName, i + 1, line + " is written more than once"));
            } else {
                ids.add(line);
            }
        }

        if (ids.isEmpty() && problems.isEmpty()) {
            problems.add(new ImportProblem(fileName, 0, "the file is empty"));
        }
        return new ImportResult<>(ids, problems);
    }

    public List<ImportProblem> checkReferences(Map<String, List<String>> attendance, String attendanceFile,
                                               List<String> courseList, List<String> studentList) {
        List<ImportProblem> problems = new ArrayList<>();
        Set<String> knownCourses = new HashSet<>(courseList);
        Set<String> knownStudents = new HashSet<>(studentList);

        for (String course : attendance.keySet()) {
            if (!courseList.isEmpty() && !knownCourses.contains(course)) {
                problems.add(new ImportProblem(attendanceFile, 0, course + " is not in the course list"));
            }
            if (!studentList.isEmpty()) {
                for (String student : attendance.get(course)) {
                    if (!knownStudents.contains(student)) {
                        problems.add(new ImportProblem(attendanceFile, 0, student + " in " + course + " is not in the student list"));
                    }
                }
            }
        }

        for (String course : courseList) {
            if (!attendance.isEmpty() && !attendance.containsKey(course)) {
                problems.add(new ImportProblem(attendanceFile, 0, course + " from the course list has no attendance list"));
            }
        }
        return problems;
    }

    private List<String> readStudentList(String line, String course, String fileName, int lineNumber, List<ImportProblem> problems) {
        if (!line.endsWith("]")) {
            problems.add(new ImportProblem(fileName, lineNumber, "the student list of " + course + " does not end with ]"));
            return null;
        }

        String inside = line.substring(1, line.length() - 1).trim();
        List<String> students = new ArrayList<>();
        if (inside.isEmpty()) {
            return students;
        }

        for (String token : inside.split(",", -1)) {
            String value = token.trim();
            boolean quoted = value.length() >= 2
                    && (value.startsWith("'") && value.endsWith("'") || value.startsWith("\"") && value.endsWith("\""));
            if (!quoted) {
                problems.add(new ImportProblem(fileName, lineNumber, "the student list of " + course + " has a value without quotes: " + shorten(value)));
                return null;
            }

            String id = value.substring(1, value.length() - 1).trim();
            if (id.isEmpty()) {
                problems.add(new ImportProblem(fileName, lineNumber, "the student list of " + course + " has an empty student ID"));
                return null;
            }
            if (students.contains(id)) {
                problems.add(new ImportProblem(fileName, lineNumber, id + " is written more than once in " + course));
            } else {
                students.add(id);
            }
        }
        return students;
    }

    private List<String> readLines(Path path) throws IOException {
        List<String> lines;
        try {
            lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (MalformedInputException e) {
            throw new IOException(path.getFileName() + " is not saved as UTF-8 text");
        }

        List<String> result = new ArrayList<>();
        for (String line : lines) {
            result.add(line.replace("﻿", "").trim());
        }
        return result;
    }

    private boolean isHeading(String line) {
        return line.toUpperCase().startsWith("ALL OF THE");
    }

    private boolean hasSeparator(String text) {
        return text.contains(";") || text.contains(",");
    }

    private String shorten(String text) {
        if (text.length() > 40) {
            return text.substring(0, 40) + "...";
        }
        return text;
    }
}
