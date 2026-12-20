package ess.wc;

import ess.se.SchedulingEngine;
import ess.se.SchedulingEngine.OccupiedSlot;

import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;


public final class ScheduleGenerator
{

    static final int MAX_ATTEMPTS = 50;
    static final long TIME_LIMIT_SECONDS = 60;

    public ScheduleResult generate(Workspace input, boolean reshuffle, BooleanSupplier cancelled)
    {
        return generate(input, reshuffle, cancelled, Map.of());
    }

    public ScheduleResult generate(Workspace input, boolean reshuffle, BooleanSupplier cancelled,
                                   Map<String, Integer> examMinutes)
    {
        PeriodSettings period = input.period();

        Map<String, List<String>> courses = new LinkedHashMap<>();
        input.attendance().forEach((course, students) -> courses.put(course, new ArrayList<>(students)));

        SchedulingEngine engine = new SchedulingEngine(period.numberOfDays(), period.breakLength(), period.slotsPerDay(),
                period.firstDay(), period.firstSlot(), new LinkedHashMap<>(input.rooms()), courses);
        engine.setSpreadEvenly(period.spreadEvenly());
        engine.setExamDurations(examMinutes, period.slotLength());

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIME_LIMIT_SECONDS);
        OccupiedSlot[][] bestSlots = null;
        Map<String, List<String>> bestUnassigned = null;
        boolean limitReached = false;
        int attempts = 0;

        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++)
        {
            if (cancelled.getAsBoolean()) throw new CancellationException();

            if (attempt > 0 || reshuffle) engine.GetNewSeed();
            engine.RunEngine();
            attempts++;

            Map<String, List<String>> unassigned = new LinkedHashMap<>(engine.getUnassignedCourses());
            if (bestUnassigned == null || unassigned.size() < bestUnassigned.size())
            {
                bestUnassigned = unassigned;
                bestSlots = engine.getSlots();
            }

            if (engine.isComplete()) break;
            if (System.nanoTime() > deadline)
            {
                limitReached = true;
                break;
            }
        }

        long totalCapacity = input.rooms().values().stream().mapToLong(Integer::longValue).sum();
        boolean impossible = input.attendance().values().stream().anyMatch(ids -> ids.size() > totalCapacity)
                || exceedsSharedStudentBound(input)
                || examMinutes.values().stream().anyMatch(minutes -> SchedulingEngine.slotsRequired(minutes, period.slotLength()) > period.slotsPerDay());
        Map<String, String> unplaced = new LinkedHashMap<>();
        for (String course : bestUnassigned.keySet())
        {
            int enrolment = input.attendance().get(course).size();
            if (SchedulingEngine.slotsRequired(examMinutes.getOrDefault(course, period.slotLength()),
                    period.slotLength()) > period.slotsPerDay())
            {
                unplaced.put(course, "Exam duration exceeds the available slots in one day");
            }
            else if (enrolment > totalCapacity)
            {
                unplaced.put(course, "Enrolment (" + enrolment + ") is larger than the total classroom capacity (" + totalCapacity + ")");
            }
            else if (!impossible)
            {
                unplaced.put(course, limitReached ? "The search time limit was reached" : "The attempt limit was reached before a place was found");
            }
            else
            {
                unplaced.put(course, "No slot or classroom satisfies the rules");
            }
        }

        List<String> violations = ScheduleVerifier.verify(input.rooms(), input.attendance(), bestSlots, unplaced, examMinutes, period.slotLength());
        if (!violations.isEmpty())
        {
            throw new IllegalStateException("The generated schedule failed verification and was discarded:\n"
                    + String.join("\n", violations));
        }

        ScheduleResult.Status status = unplaced.isEmpty() ? ScheduleResult.Status.COMPLETE
                : impossible ? ScheduleResult.Status.INFEASIBLE : ScheduleResult.Status.SEARCH_LIMIT;
        return new ScheduleResult(status, bestSlots, unplaced, attempts);
    }
    // If every pair shares a student, exams must occupy distinct, nonconsecutive slots.
    private boolean exceedsSharedStudentBound(Workspace input)
    {
        long slots = (long) input.period().numberOfDays() * ((input.period().slotsPerDay() + 1) / 2);
        if (input.attendance().size() <= slots) return false;
        var courses = input.attendance().values().stream().map(HashSet::new).toList();
        for (int i = 0; i < courses.size(); i++)
            for (int j = 0; j < i; j++)
                if (Collections.disjoint(courses.get(i), courses.get(j))) return false;
        return true;
    }
}
