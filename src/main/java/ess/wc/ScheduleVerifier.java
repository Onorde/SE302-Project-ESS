package ess.wc;

import ess.se.SchedulingEngine.OccupiedClassroom;
import ess.se.SchedulingEngine.OccupiedSlot;

import java.util.*;

final class ScheduleVerifier
{

    private static final int MAX_MESSAGES = 20;

    private ScheduleVerifier() {}

    static List<String> verify(Map<String, Integer> rooms, Map<String, List<String>> attendance,
                               OccupiedSlot[][] slots, Map<String, String> unplaced)
    {
        List<String> problems = new ArrayList<>();

        // course -> {day, slot} and course -> seats given, both counted from zero
        Map<String, int[]> where = new HashMap<>();
        Map<String, Integer> seats = new HashMap<>();

        for (int d = 0; d < slots.length; d++)
        {
            for (int s = 0; s < slots[d].length; s++)
            {
                OccupiedSlot slot = slots[d][s];
                if (slot == null) continue;

                Set<String> roomsInSlot = new HashSet<>();
                for (OccupiedClassroom oc : slot.occupiedClassrooms())
                {
                    String course = oc.courseCode();
                    String room = oc.classroomID();
                    Integer capacity = rooms.get(room);

                    if (!attendance.containsKey(course)) problems.add("Unknown course " + course + " was scheduled.");
                    if (capacity == null) problems.add("Unknown classroom " + room + " was used for " + course + ".");
                    else if (oc.roomSize() > capacity) problems.add(course + " uses " + oc.roomSize() + " seats in " + room + " (capacity " + capacity + ").");
                    if (oc.roomSize() <= 0) problems.add(course + " has no seats in " + room + ".");
                    if (!roomsInSlot.add(room)) problems.add(room + " is used twice on day " + (d + 1) + ", slot " + (s + 1) + ".");

                    int[] previous = where.putIfAbsent(course, new int[]{d, s});
                    if (previous != null && (previous[0] != d || previous[1] != s))
                    {
                        problems.add(course + " is scheduled in more than one slot.");
                    }
                    seats.merge(course, oc.roomSize(), Integer::sum);
                }
            }
        }

        Map<String, List<int[]>> perStudent = new HashMap<>();
        for (Map.Entry<String, List<String>> entry : attendance.entrySet())
        {
            String course = entry.getKey();
            boolean placed = where.containsKey(course);

            if (placed && unplaced.containsKey(course)) problems.add(course + " is both placed and unscheduled.");
            if (!placed && !unplaced.containsKey(course)) problems.add(course + " is neither placed nor reported as unscheduled.");
            if (!placed) continue;

            if (seats.getOrDefault(course, 0) != entry.getValue().size())
            {
                problems.add(course + " has " + seats.getOrDefault(course, 0) + " seats for " + entry.getValue().size() + " students.");
            }
            for (String student : entry.getValue())
            {
                perStudent.computeIfAbsent(student, k -> new ArrayList<>()).add(where.get(course));
            }
        }

        for (Map.Entry<String, List<int[]>> entry : perStudent.entrySet())
        {
            List<int[]> exams = entry.getValue();
            exams.sort(Comparator.<int[]>comparingInt(a -> a[0]).thenComparingInt(a -> a[1]));

            int examsToday = 0;
            for (int i = 0; i < exams.size(); i++)
            {
                int[] current = exams.get(i);
                boolean sameDayAsPrevious = i > 0 && exams.get(i - 1)[0] == current[0];
                examsToday = sameDayAsPrevious ? examsToday + 1 : 1;

                if (examsToday > 2) problems.add(entry.getKey() + " has more than 2 exams on day " + (current[0] + 1) + ".");
                if (sameDayAsPrevious && current[1] - exams.get(i - 1)[1] <= 1)
                {
                    problems.add(entry.getKey() + " has exams in the same or consecutive slots on day " + (current[0] + 1) + ".");
                }
            }
        }

        return problems.size() > MAX_MESSAGES ? new ArrayList<>(problems.subList(0, MAX_MESSAGES)) : problems;
    }
}
