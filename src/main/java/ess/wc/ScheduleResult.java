package ess.wc;

import ess.se.SchedulingEngine.OccupiedSlot;

import java.util.*;

public record ScheduleResult(Status status, OccupiedSlot[][] slots, Map<String, String> unplaced, int attempts)
{

    public enum Status { COMPLETE, INFEASIBLE, SEARCH_LIMIT }

    public ScheduleResult
    {
        OccupiedSlot[][] copy = new OccupiedSlot[slots.length][];
        for (int i = 0; i < slots.length; i++)
        {
            copy[i] = slots[i].clone();
        }
        slots = copy;
        unplaced = Collections.unmodifiableMap(new LinkedHashMap<>(unplaced));
    }

    public boolean isComplete()
    {
        return status == Status.COMPLETE;
    }
}
