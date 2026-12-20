package ess.wc;

import java.util.*;

public record Outcome(boolean success, int count, List<String> messages)
{

    public Outcome
    {
        messages = List.copyOf(messages);
    }

    public static Outcome ok(int count)
    {
        return new Outcome(true, count, List.of());
    }

    public static Outcome failed(List<String> messages)
    {
        return new Outcome(false, 0, messages);
    }

    public static Outcome failed(String message)
    {
        return new Outcome(false, 0, List.of(message));
    }
}
