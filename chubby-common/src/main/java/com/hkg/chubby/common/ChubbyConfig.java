package com.hkg.chubby.common;

import java.time.Duration;
import java.util.List;

public record ChubbyConfig(
        CellId cellId,
        List<ReplicaId> replicas,
        Duration sessionTimeout,
        Duration sessionGraceAfterMasterFailover,
        Duration masterLease,
        Duration keepAliveInterval,
        int maxFileBytes,
        int maxChildrenPerDirectory,
        int maxInvalidationFanout) {

    public ChubbyConfig {
        replicas = List.copyOf(replicas);
        if (replicas.size() < 3 || replicas.size() % 2 == 0) {
            throw new IllegalArgumentException("replicas must be an odd quorum-sized list with at least 3 members");
        }
        if (sessionTimeout.compareTo(keepAliveInterval) <= 0) {
            throw new IllegalArgumentException("session timeout must exceed keepalive interval");
        }
        if (maxFileBytes <= 0 || maxChildrenPerDirectory <= 0 || maxInvalidationFanout <= 0) {
            throw new IllegalArgumentException("limits must be positive");
        }
    }

    public int quorumSize() {
        return replicas.size() / 2 + 1;
    }

    public static ChubbyConfig localDefault() {
        return new ChubbyConfig(
                new CellId("local-chubby"),
                List.of(new ReplicaId(1), new ReplicaId(2), new ReplicaId(3), new ReplicaId(4), new ReplicaId(5)),
                Duration.ofSeconds(10),
                Duration.ofSeconds(20),
                Duration.ofSeconds(5),
                Duration.ofSeconds(3),
                1024 * 1024,
                10_000,
                1_000);
    }
}
