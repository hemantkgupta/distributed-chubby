package com.hkg.chubby.server;

import com.hkg.chubby.common.ChubbyClock;
import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.paxos.InMemoryPaxosCell;

public final class CellBootstrap {
    private CellBootstrap() {
    }

    public static MasterService localCell(ChubbyConfig config, ChubbyClock clock) {
        return new MasterService(config, clock, new InMemoryPaxosCell(config, clock));
    }
}
