package com.hkg.chubby.common;

public record ReplicaId(int value) implements Comparable<ReplicaId> {
    public ReplicaId {
        if (value <= 0) {
            throw new IllegalArgumentException("replica id must be positive");
        }
    }

    @Override
    public int compareTo(ReplicaId other) {
        return Integer.compare(value, other.value);
    }
}
