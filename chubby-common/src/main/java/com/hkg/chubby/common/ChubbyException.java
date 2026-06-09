package com.hkg.chubby.common;

public class ChubbyException extends RuntimeException {
    private final ChubbyError error;

    public ChubbyException(ChubbyError error, String message) {
        super(message);
        this.error = error;
    }

    public ChubbyError error() {
        return error;
    }
}
