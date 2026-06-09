package com.hkg.chubby.server;

import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;

public interface ClientInvalidationListener {
    boolean invalidate(PathName path, NodeVersion oldVersion, String reason);

    default void flushAll(String reason) {
    }
}
