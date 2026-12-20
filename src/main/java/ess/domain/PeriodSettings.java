package ess.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

public class PeriodSettings {

    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private final LocalDate firstDay;
    private final int numberOfDays;
    private final int slotsPerDay;
    private final LocalTime firstSlotStart;
    private final int slotLengthMinutes;
    private final int breakMinutes;
    private final boolean spreadEvenly;
    private final boolean finishEarly;

    public PeriodSettings(String firstDayText, int numberOfDays, int slotsPerDay,
                          String firstSlotText, int slotLengthMinutes, int breakMinutes,
                          boolean spreadEvenly, boolean finishEarly) {
        this(
                LocalDate.parse(firstDayText, DATE_FORMAT),
                numberOfDays,
                slotsPerDay,
                LocalTime.parse(firstSlotText),
                slotLengthMinutes,
                breakMinutes,
                spreadEvenly,
                finishEarly
        );
    }

    public PeriodSettings(LocalDate firstDay, int numberOfDays, int slotsPerDay,
                          LocalTime firstSlotStart, int slotLengthMinutes, int breakMinutes,
                          boolean spreadEvenly, boolean finishEarly) {
        if (numberOfDays <= 0 || slotsPerDay <= 0) {
            throw new IllegalArgumentException("Days and slots per day must be positive.");
        }
        if (slotLengthMinutes <= 0 || breakMinutes < 0) {
            throw new IllegalArgumentException("Invalid slot or break duration.");
        }
        int startMinutes = firstSlotStart.toSecondOfDay() / 60;
        int endMinutes = startMinutes + slotsPerDay * slotLengthMinutes + (slotsPerDay - 1) * breakMinutes;
        if (endMinutes >= 24 * 60) {
            throw new IllegalArgumentException("Daily exam slots must finish before midnight.");
        }
        this.firstDay = firstDay;
        this.numberOfDays = numberOfDays;
        this.slotsPerDay = slotsPerDay;
        this.firstSlotStart = firstSlotStart;
        this.slotLengthMinutes = slotLengthMinutes;
        this.breakMinutes = breakMinutes;
        this.spreadEvenly = spreadEvenly;
        this.finishEarly = !spreadEvenly && finishEarly;
    }

    public Slot slotAt(int dayIndex, int slotIndex) {
        LocalDate date = firstDay.plusDays(dayIndex);
        LocalTime start = firstSlotStart.plusMinutes((long) slotIndex * (slotLengthMinutes + breakMinutes));
        LocalTime end = start.plusMinutes(slotLengthMinutes);
        return new Slot(dayIndex, slotIndex, date, start, end);
    }

    public String getFirstDayFormatted() {
        return firstDay.format(DATE_FORMAT);
    }

    public String getFirstSlotFormatted() {
        return firstSlotStart.toString();
    }

    public LocalDate getFirstDay() { return firstDay; }
    public int getNumberOfDays() { return numberOfDays; }
    public int getSlotsPerDay() { return slotsPerDay; }
    public LocalTime getFirstSlotStart() { return firstSlotStart; }
    public int getSlotLengthMinutes() { return slotLengthMinutes; }
    public int getBreakMinutes() { return breakMinutes; }
    public boolean isSpreadEvenly() { return spreadEvenly; }
    public boolean isFinishEarly() { return finishEarly; }
}
