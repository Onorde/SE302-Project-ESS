package ess.domain;

import java.util.Objects;

public class Classroom {

    private final String name;
    private final int capacity;

    public Classroom(String name, int capacity) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Classroom name cannot be blank.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Classroom capacity must be positive: " + name);
        }
        this.name = name.trim();
        this.capacity = capacity;
    }

    public String getName() {
        return name;
    }

    public int getCapacity() {
        return capacity;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Classroom other)) return false;
        return name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }
}
