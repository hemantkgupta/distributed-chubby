package com.hkg.chubby.server;

import com.hkg.chubby.common.LogIndex;
import com.hkg.chubby.common.ReplicaId;
import java.util.Optional;

public record CellStatus(
        Optional<ReplicaId> master,
        boolean quorumAvailable,
        LogIndex commitIndex,
        int nodeCount,
        int handleCount,
        int activeSessionCount,
        boolean failoverGraceActive,
        int invalidationCount,
        int missedInvalidationAckCount) {}
