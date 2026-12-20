package ess.wc;

import ess.se.SchedulingEngine;
import ess.se.SchedulingEngine.OccupiedSlot;
import java.util.*;

public final class ScheduleVerifier {
    private record Block(int day, int first, int last, Map<String, Integer> rooms) {}

    private ScheduleVerifier() {}

    public static List<String> verify(Map<String, Integer> rooms, Map<String, List<String>> attendance,
                                      OccupiedSlot[][] slots, Map<String, String> unplaced) {
        return verify(rooms, attendance, slots, unplaced, Map.of(), 120);
    }

    public static List<String> verify(Map<String, Integer> rooms, Map<String, List<String>> attendance,
                                      OccupiedSlot[][] slots, Map<String, String> unplaced,
                                      Map<String, Integer> durations, int slotMinutes) {
        var errors = new ArrayList<String>();
        var blocks = new HashMap<String, Block>();
        for (int day = 0; day < slots.length; day++) {
            for (int index = 0; index < slots[day].length; index++) {
                var slot = slots[day][index];
                if (slot == null) continue;
                var used = new HashSet<String>();
                var allocations = new HashMap<String, Map<String, Integer>>();
                for (var room : slot.occupiedClassrooms()) {
                    String id = room.classroomID();
                    String course = room.courseCode();
                    if (!attendance.containsKey(course) || !used.add(id) || room.roomSize() <= 0
                            || room.roomSize() > rooms.getOrDefault(id, 0))
                        errors.add("Invalid room assignment for " + course + " in " + id);
                    allocations.computeIfAbsent(course, key -> new HashMap<>()).put(id, room.roomSize());
                }
                for (var entry : allocations.entrySet()) {
                    String course = entry.getKey();
                    var previous = blocks.get(course);
                    if (previous != null && (previous.day() != day || previous.last() != index - 1
                            || !previous.rooms().equals(entry.getValue())))
                        errors.add("Exam block is discontinuous or changes rooms for " + course);
                    blocks.put(course, new Block(day, previous == null ? index : previous.first(),
                            index, entry.getValue()));
                }
            }
        }
        var studentExams = new HashMap<String, List<Block>>();
        for (var entry : attendance.entrySet()) {
            String course = entry.getKey();
            var block = blocks.get(course);
            if ((block != null) == unplaced.containsKey(course))
                errors.add("Invalid placement status for " + course);
            if (block == null) continue;
            long seats = block.rooms().values().stream().mapToLong(Integer::intValue).sum();
            if (seats != entry.getValue().size()) errors.add("Wrong seat count for " + course);
            int required = SchedulingEngine.slotsRequired(durations.getOrDefault(course, slotMinutes), slotMinutes);
            if (block.last() - block.first() + 1 != required) errors.add("Wrong block length for " + course);
            for (String id : entry.getValue()) studentExams.computeIfAbsent(id, key -> new ArrayList<>()).add(block);
        }
        studentExams.forEach((student, exams) -> {
            exams.sort(Comparator.comparingInt(Block::day).thenComparingInt(Block::first));
            Block previous = null;
            int today = 0;
            for (Block exam : exams) {
                boolean sameDay = previous != null && exam.day() == previous.day();
                today = sameDay ? today + 1 : 1;
                if (today > 2 || (sameDay && exam.first() - previous.last() <= 1))
                    errors.add("Student timetable conflicts for " + student);
                previous = exam;
            }
        });
        return errors.stream().limit(20).toList();
    }
}
