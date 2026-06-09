package com.hkg.chubby.paxos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.FakeClock;
import com.hkg.chubby.common.PaxosCommand;
import com.hkg.chubby.common.ReplicaId;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class InMemoryPaxosCellTest {
    @Test
    void commitsWithQuorum() {
        InMemoryPaxosCell cell = new InMemoryPaxosCell(ChubbyConfig.localDefault(), new FakeClock(0));

        CommittedEntry entry = cell.commit(new PaxosCommand.NoOp("test"));

        assertThat(entry.index().value()).isGreaterThan(0);
        assertThat(cell.committedLog()).extracting(CommittedEntry::command)
                .contains(new PaxosCommand.NoOp("test"));
    }

    @Test
    void electsNewMasterWhenOldMasterDies() {
        FakeClock clock = new FakeClock(0);
        InMemoryPaxosCell cell = new InMemoryPaxosCell(ChubbyConfig.localDefault(), clock);
        ReplicaId originalMaster = cell.currentMaster().orElseThrow();

        cell.setReplicaAvailable(originalMaster, false);
        cell.commit(new PaxosCommand.NoOp("after failover"));

        assertThat(cell.currentMaster()).isPresent();
        assertThat(cell.currentMaster().orElseThrow()).isNotEqualTo(originalMaster);
    }

    @Test
    void failsClosedWithoutQuorum() {
        InMemoryPaxosCell cell = new InMemoryPaxosCell(ChubbyConfig.localDefault(), new FakeClock(0));

        cell.setReplicaAvailable(new ReplicaId(1), false);
        cell.setReplicaAvailable(new ReplicaId(2), false);
        cell.setReplicaAvailable(new ReplicaId(3), false);

        assertThatThrownBy(() -> cell.commit(new PaxosCommand.NoOp("no quorum")))
                .isInstanceOf(ChubbyException.class)
                .hasMessageContaining("quorum");
    }

    @Test
    void leaseExpiryTriggersElectionOnNextCommit() {
        FakeClock clock = new FakeClock(0);
        InMemoryPaxosCell cell = new InMemoryPaxosCell(ChubbyConfig.localDefault(), clock);
        long oldDeadline = cell.masterLeaseDeadlineMillis();

        clock.advance(Duration.ofSeconds(10));
        cell.commit(new PaxosCommand.NoOp("renew by commit"));

        assertThat(cell.masterLeaseDeadlineMillis()).isGreaterThan(oldDeadline);
    }
}
