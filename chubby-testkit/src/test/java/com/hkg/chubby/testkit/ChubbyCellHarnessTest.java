package com.hkg.chubby.testkit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hkg.chubby.client.ChubbyClient;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.NodeKind;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.ReplicaId;
import com.hkg.chubby.namespace.OpenHandle;
import com.hkg.chubby.session.SessionLease;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class ChubbyCellHarnessTest {
    @Test
    void harnessSurvivesMasterFailureWithSessionGrace() {
        ChubbyCellHarness harness = ChubbyCellHarness.start();
        SessionLease session = harness.masterService().createSession();

        harness.advance(Duration.ofSeconds(11));
        harness.killCurrentMaster();
        harness.masterService().keepAlive(session.sessionId());

        assertThat(harness.masterService().status().activeSessionCount()).isEqualTo(1);
    }

    @Test
    void protectedResourceRejectsOldHolderAfterRegrant() {
        ChubbyCellHarness harness = ChubbyCellHarness.start();
        ChubbyClient a = new ChubbyClient(harness.masterService());
        ChubbyClient b = new ChubbyClient(harness.masterService());
        a.startSession();
        b.startSession();
        PathName path = new PathName("/lock");
        harness.masterService().create(a.sessionId(), path, NodeKind.FILE, new byte[0]);
        OpenHandle ah = a.open(path, 0);
        OpenHandle bh = b.open(path, 0);
        a.acquire(ah, path, LockMode.EXCLUSIVE, false);
        String stale = a.sequencer(ah, path);
        b.acquire(bh, path, LockMode.EXCLUSIVE, false);
        a.release(ah, path);
        FakeProtectedResource resource = new FakeProtectedResource(harness.masterService());

        assertThatThrownBy(() -> resource.write(stale, new byte[] {1}))
                .hasMessageContaining("stale");
    }

    @Test
    void minorityPartitionStillAllowsProgressButMajorityLossFailsClosed() {
        ChubbyCellHarness harness = ChubbyCellHarness.start();
        ChubbyClient client = new ChubbyClient(harness.masterService());
        client.startSession();
        harness.partitionMinority();
        client.createFile(new PathName("/still-up"), new byte[] {1});

        harness.partitionMajority();

        assertThatThrownBy(() -> client.createFile(new PathName("/down"), new byte[] {2}))
                .isInstanceOf(ChubbyException.class)
                .hasMessageContaining("quorum");
    }

    @Test
    void networkGateModelsBidirectionalDropsAndHealing() {
        NetworkGate gate = new NetworkGate();
        ReplicaId one = new ReplicaId(1);
        ReplicaId two = new ReplicaId(2);

        gate.drop(one, two);
        assertThat(gate.allows(one, two)).isFalse();
        assertThat(gate.allows(two, one)).isFalse();

        gate.heal(one, two);
        assertThat(gate.allows(one, two)).isTrue();
    }
}
