package com.hkg.chubby.common;

import java.util.Objects;

public record PathName(String value) implements Comparable<PathName> {
    public static final PathName ROOT = new PathName("/");

    public PathName {
        Objects.requireNonNull(value, "path");
        if (!value.startsWith("/")) {
            throw new IllegalArgumentException("path must start with /");
        }
        if (value.length() > 1 && value.endsWith("/")) {
            throw new IllegalArgumentException("path must not end with /");
        }
        if (value.contains("//")) {
            throw new IllegalArgumentException("path must not contain empty segments");
        }
    }

    public PathName parent() {
        if (this.equals(ROOT)) {
            return ROOT;
        }
        int index = value.lastIndexOf('/');
        return index == 0 ? ROOT : new PathName(value.substring(0, index));
    }

    public String name() {
        if (this.equals(ROOT)) {
            return "/";
        }
        return value.substring(value.lastIndexOf('/') + 1);
    }

    @Override
    public int compareTo(PathName other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
