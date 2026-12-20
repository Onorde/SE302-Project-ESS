package ess.se;

import java.util.*;
import java.util.stream.Collectors;

public class SchedulingEngine
{

    private final int numberOfDays;
    private final int slotsPerDay;

    // slotDay records the day slotNumber records which slot in that day is occupied
    public record OccupiedSlot(List<String> students, int slotDay, int slotNumber, List<OccupiedClassroom> occupiedClassrooms){}
    public record OccupiedClassroom(String classroomID, int roomSize, String courseCode){}

    LinkedHashMap<String, Integer> classrooms;

    Map<String, List<String>> allCourses;
    Map<String, List<String>> unassignedCourses;

    // [Days][slots per day] !! BOTH COUNT FROM ZERO
    private OccupiedSlot[][] slots;
    boolean schedulingNormal = true;
    private Map<String, Integer> courseMinutes = Map.of();
    private int slotMinutes = 120;

    public static int slotsRequired(int minutes, int slotMinutes) {
        if (minutes < 1 || slotMinutes < 1) throw new IllegalArgumentException("Exam and slot lengths must be positive.");
        return 1 + (minutes - 1) / slotMinutes;
    }

    public void setExamDurations(Map<String, Integer> minutes, int slotLength) {
        courseMinutes = Map.copyOf(minutes);
        slotMinutes = slotLength;
    }

    private boolean spreadEvenly = false;
    
    public List<String> errors = new ArrayList<>();



    public SchedulingEngine(int numberOfDays, int breakBetweenSLots, int slotsPerDay,
                            String firstSlot, String timeOfFirstSLot,
                            Map<String, Integer> classrooms, Map<String, List<String>> courses)
    {
        this.numberOfDays = numberOfDays;
        this.slotsPerDay = slotsPerDay;

        // Sorted from the largest classroom size to the smallest size
        this.classrooms = classrooms.entrySet().stream().sorted(Map.Entry.comparingByValue(Comparator.reverseOrder())).collect(Collectors.toMap(
                Map.Entry::getKey,
                Map.Entry::getValue,
                (e1, e2) -> e1, LinkedHashMap::new
        ));


        allCourses = new LinkedHashMap<>();
        courses.forEach((course, students) -> allCourses.put(course, new ArrayList<>(students)));
        unassignedCourses = new LinkedHashMap<>(allCourses);

        slots = new OccupiedSlot[numberOfDays][slotsPerDay];
    }


    public void setSpreadEvenly(boolean spreadEvenly)
    {
        this.spreadEvenly = spreadEvenly;
    }

    public void RunEngine()
    {
        if (!schedulingNormal) return;

        errors.clear();
        slots = new OccupiedSlot[numberOfDays][slotsPerDay];
        unassignedCourses = new LinkedHashMap<>(allCourses);

        List<Map<String, Integer>> dailyExamTrackers = new ArrayList<>(numberOfDays);
        for (int i = 0; i < numberOfDays; i++)
        {
            dailyExamTrackers.add(new HashMap<>());
        }

        if (spreadEvenly)
        {
            for (int j = 0; j < slotsPerDay; j++)
            {
                for (int i = 0; i < numberOfDays; i++)
                {
                    fillSlot(i, j, dailyExamTrackers.get(i));
                }
            }
        }
        else
        {
            for (int i = 0; i < numberOfDays; i++)
            {
                for (int j = 0; j < slotsPerDay; j++)
                {
                    fillSlot(i, j, dailyExamTrackers.get(i));
                }
            }
        }
    }

    private void fillSlot(int dayIndex, int slotIndex, Map<String, Integer> studentExamLimitTracker)
    {
        Iterator<Map.Entry<String, List<String>>> iterator = unassignedCourses.entrySet().iterator();
        while (iterator.hasNext()) {
            var course = iterator.next();
            String code = course.getKey();
            List<String> students = course.getValue();
            int length = slotsRequired(courseMinutes.getOrDefault(code, slotMinutes), slotMinutes);
            if (length > slotsPerDay - slotIndex || students.isEmpty()) continue;
            int end = slotIndex + length;
            if (students.stream().anyMatch(id -> studentExamLimitTracker.getOrDefault(id, 0) >= 2))
                continue;

            Set<String> nearbyStudents = new HashSet<>();
            for (int index = Math.max(0, slotIndex - 1); index < Math.min(slotsPerDay, end + 1); index++) {
                OccupiedSlot used = slots[dayIndex][index];
                if (used != null) nearbyStudents.addAll(used.students());
            }
            if (!Collections.disjoint(nearbyStudents, students)) continue;

            var freeRooms = new LinkedHashMap<>(classrooms);
            for (int index = slotIndex; index < end; index++) {
                OccupiedSlot used = slots[dayIndex][index];
                if (used != null) used.occupiedClassrooms().forEach(room -> freeRooms.remove(room.classroomID()));
            }
            var chosenRooms = selectClassrooms(freeRooms, students.size());
            if (chosenRooms == null) continue;

            var allocations = new ArrayList<OccupiedClassroom>();
            int remaining = students.size();
            for (var room : chosenRooms) {
                int count = Math.min(room.getValue(), remaining);
                remaining -= count;
                allocations.add(new OccupiedClassroom(room.getKey(), count, code));
            }
            for (int index = slotIndex; index < end; index++) {
                OccupiedSlot old = slots[dayIndex][index];
                var slotStudents = new ArrayList<>(students);
                var occupied = new ArrayList<>(allocations);
                if (old != null) {
                    slotStudents.addAll(old.students());
                    occupied.addAll(old.occupiedClassrooms());
                }
                slots[dayIndex][index] = new OccupiedSlot(List.copyOf(slotStudents), dayIndex, index, List.copyOf(occupied));
            }
            students.forEach(id -> studentExamLimitTracker.merge(id, 1, Integer::sum));
            iterator.remove();
        }
    }

    private List<Map.Entry<String, Integer>> selectClassrooms(LinkedHashMap<String, Integer> emptyClassrooms, int requiredSeats)
    {
        if (requiredSeats <= 0) return List.of();
        long totalAvailable = emptyClassrooms.values().stream().mapToLong(Integer::intValue).sum();
        if (totalAvailable < requiredSeats) return null;

        List<Map.Entry<String, Integer>> remaining = new ArrayList<>(emptyClassrooms.entrySet());
        List<Map.Entry<String, Integer>> selected = new ArrayList<>();
        int left = requiredSeats;

        while (left > 0 && !remaining.isEmpty())
        {
            // Find the smallest room that can fit all remaining students (remaining is sorted largest to smallest)
            Map.Entry<String, Integer> bestSingle = null;
            for (int idx = remaining.size() - 1; idx >= 0; idx--)
            {
                if (remaining.get(idx).getValue() >= left)
                {
                    bestSingle = remaining.remove(idx);
                    break;
                }
            }
            if (bestSingle != null)
            {
                selected.add(bestSingle);
                left -= bestSingle.getValue();
            }
            else
            {
                // Otherwise take the largest available room
                Map.Entry<String, Integer> largest = remaining.remove(0);
                selected.add(largest);
                left -= largest.getValue();
            }
        }
        return left <= 0 ? selected : null;
    }

    public OccupiedSlot[][] getSlots() { return slots; }

    public Map<String, List<String>> getUnassignedCourses() { return Collections.unmodifiableMap(unassignedCourses); }

    public boolean isComplete() { return unassignedCourses.isEmpty(); }

    // Randomizes the order of the courses in the case that the previous seed was infeasible
    public void GetNewSeed()
    {
        List<Map.Entry<String, List<String>>> originalSeed = new ArrayList<>(allCourses.entrySet());

        Collections.shuffle(originalSeed);

        allCourses.clear();

        for (Map.Entry<String, List<String>> entry : originalSeed)
            allCourses.put(entry.getKey(), entry.getValue());

        unassignedCourses = new LinkedHashMap<>(allCourses);
    }
}
