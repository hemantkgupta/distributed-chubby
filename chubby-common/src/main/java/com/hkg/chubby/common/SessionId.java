package com.hkg.chubby.common;

import java.util.UUID;

public record SessionId(long highBits, long lowBits) {
    public static SessionId random() {
        UUID uuid = UUID.randomUUID();
        return new SessionId(uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());
    }

    @Override
    public String toString() {
        return new UUID(highBits, lowBits).toString();
    }
}
