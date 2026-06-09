package com.hkg.chubby.common;

public record CellId(String value) {
    public CellId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("cell id is required");
        }
    }
}
