package com.hkg.chubby.common;

public interface ChubbyClock {
    long nowMillis();

    static ChubbyClock system() {
        return System::currentTimeMillis;
    }
}
