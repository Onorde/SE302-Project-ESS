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


        allCourses = courses;
        unassignedCourses = courses;
        
        slots = new OccupiedSlot[numberOfDays][slotsPerDay];
    }


    public void RunEngine()
    {
        if (schedulingNormal)
        {
            
            for (int i = 0; i < numberOfDays; i++)
            {
                HashMap<String, Integer> studentExamLimitTracker = new HashMap<>();
                List<String> prevSlotsStudents = new ArrayList<>();
                int currentSlot = 0;
                for (int j = 0; j < slotsPerDay; j++)
                {
                    LinkedHashMap<String, Integer> emptyClassrooms = classrooms;
                    List<OccupiedClassroom> occupiedClassrooms = new ArrayList<>();


                    for (Map.Entry<String, List<String>> entry : unassignedCourses.entrySet())
                    {
                        boolean studentLimitError = false;
                        boolean sizeErrorAtCurrentCourse = false;
                        boolean concurrencyError = false;
                        String courseID = entry.getKey();
                        List<String> studentList = entry.getValue();
                        int classSize = studentList.size();
                        
                        for (String student : studentList)
                        {
                            if (studentExamLimitTracker.getOrDefault(student, 0) >= 2)
                            {
                                studentLimitError = true;
                                errors.add("A student can not have more than 2 exams in a day");
                                break;
                            }
                        }

                        
                        for (int k = 0; k < emptyClassrooms.size(); k++) 
                        {
                            Map.Entry<String, Integer> classroom = emptyClassrooms.entrySet().stream().skip(k).findFirst().orElse(null);
                            int roomSize = classroom.getValue();
                            
                            if (roomSize < classSize)
                            {
                                classSize = classSize - roomSize;
                                occupiedClassrooms.add(new OccupiedClassroom(classroom.getKey(), roomSize, courseID));
                                emptyClassrooms.remove(classroom.getKey());
                            }
                            int counter = k;
                            while (k == emptyClassrooms.size() - 1) 
                            {
                                
                                Map.Entry<String, Integer> classroomReversed = emptyClassrooms.reversed().entrySet().stream().skip(counter).findFirst().orElse(null);
                                roomSize = classroomReversed.getValue();
                                
                                if (roomSize > classSize)
                                {
                                    classSize = classSize - roomSize;
                                    occupiedClassrooms.add(new OccupiedClassroom(classroom.getKey(), roomSize, courseID));
                                    emptyClassrooms.remove(classroom.getKey());
                                }
                                
                                counter = counter - 1;
                                
                                if (counter == 0)
                                {
                                    sizeErrorAtCurrentCourse = true;
                                    errors.add("Not enough room size for course");
                                    break;
                                }
                            }
                        }

                        if (currentSlot != 0)
                            for (String student : slots[i][currentSlot - 1].students)
                            {

                                if (studentList.contains(student))
                                {
                                    errors.add("A student must have at least 1 time slot of break between exams");
                                    concurrencyError = true;
                                }
                                    
                            }
                        
                        if (!studentLimitError && !sizeErrorAtCurrentCourse && !concurrencyError)
                        {
                            for (String student : studentList)
                            {
                                if (studentExamLimitTracker.containsKey(student)) 
                                    studentExamLimitTracker.replace(student, studentExamLimitTracker.get(student) + 1);
                                else 
                                    studentExamLimitTracker.put(student, 1);
                                
                                prevSlotsStudents.add(student);
                            }
                        }
                    }
                    
                    slots[i][currentSlot] = new OccupiedSlot(prevSlotsStudents, i, currentSlot, occupiedClassrooms);
                    
                    currentSlot = currentSlot + 1;
                }
            }
        }
    }

    public OccupiedSlot[][] getSlots() { return slots; }

    // Randomizes the order of the courses in the case that the previous seed was infeasible
    public void GetNewSeed()
    {
        List<Map.Entry<String, List<String>>> originalSeed = new ArrayList<>(allCourses.entrySet());

        Collections.shuffle(originalSeed);

        allCourses.clear();

        for (Map.Entry<String, List<String>> entry : originalSeed)
            allCourses.put(entry.getKey(), entry.getValue());

        unassignedCourses = allCourses;
    }
}
