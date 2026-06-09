package com.hkg.chubby.server;

import com.hkg.chubby.namespace.LockGrant;
import java.util.Optional;

public record LockAcquireResult(boolean acquired, Optional<LockGrant> grant) {
    public static LockAcquireResult acquired(LockGrant grant) {
        return new LockAcquireResult(true, Optional.of(grant));
    }

    public static LockAcquireResult queued() {
        return new LockAcquireResult(false, Optional.empty());
    }
}
