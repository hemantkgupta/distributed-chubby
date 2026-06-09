package com.hkg.chubby.namespace;

import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockGeneration;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;

public record LockGrant(
        PathName path,
        SessionId sessionId,
        HandleId handleId,
        LockMode mode,
        LockGeneration generation,
        long acquiredAtMillis) {}
