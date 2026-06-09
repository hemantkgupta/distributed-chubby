package com.hkg.chubby.common;

public record NodeVersion(long value) implements Comparable<NodeVersion> {
    public static final NodeVersion ZERO = new NodeVersion(0);

    public NodeVersion {
        if (value < 0) {
            throw new IllegalArgumentException("node version must be non-negative");
        }
    }

    public NodeVersion next() {
        return new NodeVersion(value + 1);
    }

    @Override
    public int compareTo(NodeVersion other) {
        return Long.compare(value, other.value);
    }
}
