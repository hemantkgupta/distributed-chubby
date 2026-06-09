package com.hkg.chubby.testkit;

import java.time.Duration;
import java.util.function.BooleanSupplier;

public final class Eventually {
    private Eventually() {
    }

    public static void eventually(BooleanSupplier condition, Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        AssertionError last = null;
        while (System.nanoTime() < deadline) {
            try {
                if (condition.getAsBoolean()) {
                    return;
                }
            } catch (AssertionError error) {
                last = error;
            }
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError("interrupted while waiting", e);
            }
        }
        if (last != null) {
            throw last;
        }
        throw new AssertionError("condition did not become true within " + timeout);
    }
}
