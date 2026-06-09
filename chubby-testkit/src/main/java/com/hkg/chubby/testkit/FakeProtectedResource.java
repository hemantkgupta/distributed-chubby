package com.hkg.chubby.testkit;

import com.hkg.chubby.common.ChubbyError;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.LockGeneration;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.namespace.Sequencer;
import com.hkg.chubby.namespace.SequencerCodec;
import com.hkg.chubby.server.MasterService;
import java.util.HashMap;
import java.util.Map;

public final class FakeProtectedResource {
    private final MasterService masterService;
    private final Map<PathName, LockGeneration> highestAccepted = new HashMap<>();

    public FakeProtectedResource(MasterService masterService) {
        this.masterService = masterService;
    }

    public synchronized void write(String sequencer, byte[] ignoredPayload) {
        masterService.verifySequencer(sequencer);
        Sequencer decoded = SequencerCodec.decode(sequencer);
        LockGeneration highest = highestAccepted.get(decoded.path());
        if (highest != null && decoded.generation().compareTo(highest) < 0) {
            throw new ChubbyException(ChubbyError.STALE_SEQUENCER, "resource rejected older generation");
        }
        highestAccepted.put(decoded.path(), decoded.generation());
    }
}
