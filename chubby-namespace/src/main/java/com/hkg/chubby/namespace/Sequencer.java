package com.hkg.chubby.namespace;

import com.hkg.chubby.common.CellId;
import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockGeneration;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;

public record Sequencer(
        CellId cellId,
        PathName path,
        LockMode mode,
        LockGeneration generation,
        SessionId sessionId,
        HandleId handleId,
        long issuedAtMillis) {}
