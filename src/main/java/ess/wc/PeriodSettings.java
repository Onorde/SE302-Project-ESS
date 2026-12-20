package ess.wc;

import java.time.*;
import java.time.format.*;
import java.util.*;

// Exam period settings
public record PeriodSettings(String firstDay, int numberOfDays, int slotsPerDay, String firstSlot,
                             int slotLength, int breakLength, boolean spreadEvenly, boolean finishEarly)
{

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);

    public static PeriodSettings defaults()
    {
        return new PeriodSettings("04.01.2027", 10, 4, "09:00", 120, 30, false, false);
    }

    public List<String> validate()
    {
        List<String> errors = new ArrayList<>();
        boolean dateOk = true;

        try
        {
            LocalDate.parse(firstDay == null ? "" : firstDay, DATE);
        }
        catch (DateTimeParseException e)
        {
            dateOk = false;
            errors.add("The first exam day must be a real date written as dd.mm.yyyy.");
        }

        LocalTime start = null;
        if (firstSlot != null && firstSlot.matches("\\d{2}:\\d{2}"))
        {
            try
            {
                start = LocalTime.parse(firstSlot);
            }
            catch (DateTimeParseException ignored)
            {
            }
        }
        if (start == null) errors.add("The first slot start must be a real time written as hh:mm.");

        if (numberOfDays < 1) errors.add("There must be at least one exam day.");
        if (slotsPerDay < 1) errors.add("There must be at least one slot per day.");
        if (slotLength <= 0) errors.add("The slot length must be positive.");
        if (breakLength < 0) errors.add("The break between slots cannot be negative.");

        if (dateOk && start != null && slotsPerDay >= 1 && slotLength > 0 && breakLength >= 0)
        {
            long end = start.toSecondOfDay() / 60 + (long) slotsPerDay * slotLength + (long) (slotsPerDay - 1) * breakLength;
            if (end >= 24 * 60) errors.add("The last exam must end before midnight.");
        }
        return errors;
    }

    public LocalDate startDate()
    {
        return LocalDate.parse(firstDay, DATE);
    }

    // start = firstStart + index * (duration + break)
    public LocalTime slotStart(int index)
    {
        return LocalTime.parse(firstSlot).plusMinutes((long) index * (slotLength + breakLength));
    }

    // end = start + duration
    public LocalTime slotEnd(int index)
    {
        return slotStart(index).plusMinutes(slotLength);
    }

    public String slotLabel(int index)
    {
        return slotStart(index) + " - " + slotEnd(index);
    }
}
