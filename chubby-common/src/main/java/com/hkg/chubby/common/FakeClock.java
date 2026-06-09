package com.hkg.chubby.common;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

public final class FakeClock implements ChubbyClock {
    private final AtomicLong nowMillis;

    public FakeClock(long initialMillis) {
        this.nowMillis = new AtomicLong(initialMillis);
    }

    @Override
    public long nowMillis() {
        return nowMillis.get();
    }

    public long advance(Duration duration) {
        return nowMillis.addAndGet(duration.toMillis());
    }
}
