package com.hkg.chubby.common;

import java.util.UUID;

public record HandleId(long highBits, long lowBits) {
    public static HandleId random() {
        UUID uuid = UUID.randomUUID();
        return new HandleId(uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());
    }

    @Override
    public String toString() {
        return new UUID(highBits, lowBits).toString();
    }
}
