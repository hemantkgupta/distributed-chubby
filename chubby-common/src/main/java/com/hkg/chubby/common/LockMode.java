package com.hkg.chubby.common;

public enum LockMode {
    NONE,
    SHARED,
    EXCLUSIVE;

    public boolean compatibleWith(LockMode requested) {
        return this == NONE
                || requested == NONE
                || (this == SHARED && requested == SHARED);
    }
}
