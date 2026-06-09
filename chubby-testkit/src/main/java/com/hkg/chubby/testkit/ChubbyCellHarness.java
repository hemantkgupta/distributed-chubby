package com.hkg.chubby.testkit;

import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.FakeClock;
import com.hkg.chubby.common.ReplicaId;
import com.hkg.chubby.server.CellBootstrap;
import com.hkg.chubby.server.MasterService;
import java.time.Duration;

public final class ChubbyCellHarness {
    private final FakeClock clock;
    private final MasterService masterService;

    private ChubbyCellHarness(ChubbyConfig config, long initialMillis) {
        this.clock = new FakeClock(initialMillis);
        this.masterService = CellBootstrap.localCell(config, clock);
    }

    public static ChubbyCellHarness start() {
        return new ChubbyCellHarness(ChubbyConfig.localDefault(), 0);
    }

    public MasterService masterService() {
        return masterService;
    }

    public FakeClock clock() {
        return clock;
    }

    public void advance(Duration duration) {
        clock.advance(duration);
    }

    public void killCurrentMaster() {
        ReplicaId master = masterService.status().master().orElseThrow();
        masterService.markReplicaAvailable(master, false);
    }

    public void partitionMinority() {
        masterService.markReplicaAvailable(new ReplicaId(4), false);
        masterService.markReplicaAvailable(new ReplicaId(5), false);
    }

    public void partitionMajority() {
        masterService.markReplicaAvailable(new ReplicaId(1), false);
        masterService.markReplicaAvailable(new ReplicaId(2), false);
        masterService.markReplicaAvailable(new ReplicaId(3), false);
    }
}
