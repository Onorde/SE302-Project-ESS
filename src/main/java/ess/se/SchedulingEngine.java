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
        LinkedHashMap<String, Integer> emptyClassrooms = new LinkedHashMap<>(classrooms);
        List<OccupiedClassroom> occupiedClassrooms = new ArrayList<>();
        Set<String> currentSlotStudents = new HashSet<>();
        Set<String> prevSlotStudents = (slotIndex > 0 && slots[dayIndex][slotIndex - 1] != null)
                ? new HashSet<>(slots[dayIndex][slotIndex - 1].students())
                : Set.of();

        Iterator<Map.Entry<String, List<String>>> iterator = unassignedCourses.entrySet().iterator();
        while (iterator.hasNext())
        {
            Map.Entry<String, List<String>> entry = iterator.next();
            String courseID = entry.getKey();
            List<String> studentList = entry.getValue();

            boolean conflict = false;
            for (String student : studentList)
            {
                if (studentExamLimitTracker.getOrDefault(student, 0) >= 2)
                {
                    errors.add("A student can not have more than 2 exams in a day");
                    conflict = true;
                    break;
                }
                if (currentSlotStudents.contains(student))
                {
                    errors.add("A student can not have two exams in the same slot");
                    conflict = true;
                    break;
                }
                if (prevSlotStudents.contains(student))
                {
                    errors.add("A student must have at least 1 time slot of break between exams");
                    conflict = true;
                    break;
                }
            }
            if (conflict) continue;

            List<Map.Entry<String, Integer>> chosenRooms = selectClassrooms(emptyClassrooms, studentList.size());
            if (chosenRooms == null)
            {
                errors.add("Not enough room size for course");
                continue;
            }

            int remainingStudents = studentList.size();
            for (Map.Entry<String, Integer> room : chosenRooms)
            {
                int seatsAssigned = Math.min(room.getValue(), remainingStudents);
                remainingStudents -= seatsAssigned;
                occupiedClassrooms.add(new OccupiedClassroom(room.getKey(), seatsAssigned, courseID));
                emptyClassrooms.remove(room.getKey());
            }
            for (String student : studentList)
            {
                studentExamLimitTracker.merge(student, 1, Integer::sum);
                currentSlotStudents.add(student);
            }
            iterator.remove();
        }

        slots[dayIndex][slotIndex] = new OccupiedSlot(new ArrayList<>(currentSlotStudents), dayIndex, slotIndex, occupiedClassrooms);
    }

    private List<Map.Entry<String, Integer>> selectClassrooms(LinkedHashMap<String, Integer> emptyClassrooms, int requiredSeats)
    {
        if (requiredSeats <= 0) return List.of();
        int totalAvailable = emptyClassrooms.values().stream().mapToInt(Integer::intValue).sum();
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
