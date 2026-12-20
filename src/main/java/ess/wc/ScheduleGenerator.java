package ess.wc;

import ess.se.SchedulingEngine;
import ess.se.SchedulingEngine.OccupiedSlot;

import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;


final class ScheduleGenerator
{

    static final int MAX_ATTEMPTS = 50;
    static final long TIME_LIMIT_SECONDS = 60;

    ScheduleResult generate(Workspace input, boolean reshuffle, BooleanSupplier cancelled)
    {
        PeriodSettings period = input.period();

        Map<String, List<String>> courses = new LinkedHashMap<>();
        input.attendance().forEach((course, students) -> courses.put(course, new ArrayList<>(students)));

        SchedulingEngine engine = new SchedulingEngine(period.numberOfDays(), period.breakLength(), period.slotsPerDay(),
                period.firstDay(), period.firstSlot(), new LinkedHashMap<>(input.rooms()), courses);
        engine.setSpreadEvenly(period.spreadEvenly());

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

        int totalCapacity = input.rooms().values().stream().mapToInt(Integer::intValue).sum();
        Map<String, String> unplaced = new LinkedHashMap<>();
        for (String course : bestUnassigned.keySet())
        {
            int enrolment = input.attendance().get(course).size();
            if (enrolment > totalCapacity)
            {
                unplaced.put(course, "Enrolment (" + enrolment + ") is larger than the total classroom capacity (" + totalCapacity + ")");
            }
            else if (limitReached)
            {
                unplaced.put(course, "The search time limit was reached before a place was found");
            }
            else
            {
                unplaced.put(course, "No slot or classroom satisfies the rules");
            }
        }

        List<String> violations = ScheduleVerifier.verify(input.rooms(), input.attendance(), bestSlots, unplaced);
        if (!violations.isEmpty())
        {
            throw new IllegalStateException("The generated schedule failed verification and was discarded:\n"
                    + String.join("\n", violations));
        }

        ScheduleResult.Status status = unplaced.isEmpty() ? ScheduleResult.Status.COMPLETE
                : limitReached ? ScheduleResult.Status.SEARCH_LIMIT
                : ScheduleResult.Status.INFEASIBLE;
        return new ScheduleResult(status, bestSlots, unplaced, attempts);
    }
}
