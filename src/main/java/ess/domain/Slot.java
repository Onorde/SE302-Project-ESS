package ess.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

public class Slot {

    private final int dayIndex;
    private final int slotIndex;
    private final LocalDate date;
    private final LocalTime startTime;
    private final LocalTime endTime;

    public Slot(int dayIndex, int slotIndex, LocalDate date, LocalTime startTime, LocalTime endTime) {
        if (dayIndex < 0 || slotIndex < 0) {
            throw new IllegalArgumentException("Day and slot indices must be non-negative.");
        }
        this.dayIndex = dayIndex;
        this.slotIndex = slotIndex;
        this.date = Objects.requireNonNull(date, "date");
        this.startTime = Objects.requireNonNull(startTime, "startTime");
        this.endTime = Objects.requireNonNull(endTime, "endTime");
    }

    public int getDayIndex() {
        return dayIndex;
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public String formatTimeRange() {
        return startTime + " - " + endTime;
    }
}
