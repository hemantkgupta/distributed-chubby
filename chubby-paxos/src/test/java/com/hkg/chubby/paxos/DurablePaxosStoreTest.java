package com.hkg.chubby.paxos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hkg.chubby.common.Ballot;
import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.FakeClock;
import com.hkg.chubby.common.LogIndex;
import com.hkg.chubby.common.PaxosCommand;
import com.hkg.chubby.common.ReplicaId;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DurablePaxosStoreTest {
    @TempDir
    java.nio.file.Path tempDir;

    @Test
    void promiseAndCommittedEntriesSurviveRestart() {
        InMemoryPaxosCell first = new InMemoryPaxosCell(ChubbyConfig.localDefault(), new FakeClock(0), tempDir);
        first.commit(new PaxosCommand.NoOp("persisted"));
        LogIndex firstIndex = first.commitIndex();

        InMemoryPaxosCell recovered = new InMemoryPaxosCell(ChubbyConfig.localDefault(), new FakeClock(0), tempDir);

        assertThat(recovered.commitIndex().value()).isGreaterThan(firstIndex.value());
        assertThat(recovered.committedLog()).extracting(CommittedEntry::command)
                .anyMatch(command -> command.equals(new PaxosCommand.NoOp("persisted")));
    }

    @Test
    void stateFileRejectsChecksumMismatch() throws IOException {
        ReplicaId replicaId = new ReplicaId(1);
        DurablePaxosStore store = new DurablePaxosStore(replicaId, tempDir);
        store.saveState(new Ballot(7, replicaId), new LogIndex(3));
        byte[] bytes = Files.readAllBytes(store.stateFile());
        bytes[bytes.length - 1] ^= 0x01;
        Files.write(store.stateFile(), bytes);

        assertThatThrownBy(store::loadState)
                .isInstanceOf(ChubbyException.class)
                .hasMessageContaining("corrupt");
    }
}
