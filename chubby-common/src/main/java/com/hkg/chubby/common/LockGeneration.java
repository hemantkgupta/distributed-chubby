package com.hkg.chubby.common;

public record LockGeneration(long value) implements Comparable<LockGeneration> {
    public static final LockGeneration ZERO = new LockGeneration(0);

    public LockGeneration {
        if (value < 0) {
            throw new IllegalArgumentException("lock generation must be non-negative");
        }
    }

    public LockGeneration next() {
        return new LockGeneration(value + 1);
    }

    @Override
    public int compareTo(LockGeneration other) {
        return Long.compare(value, other.value);
    }
}
