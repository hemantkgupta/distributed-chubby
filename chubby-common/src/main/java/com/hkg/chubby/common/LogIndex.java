package com.hkg.chubby.common;

public record LogIndex(long value) implements Comparable<LogIndex> {
    public static final LogIndex ZERO = new LogIndex(0);

    public LogIndex {
        if (value < 0) {
            throw new IllegalArgumentException("log index must be non-negative");
        }
    }

    public LogIndex next() {
        return new LogIndex(value + 1);
    }

    @Override
    public int compareTo(LogIndex other) {
        return Long.compare(value, other.value);
    }
}
