package com.hkg.chubby.paxos;

import com.hkg.chubby.common.Ballot;
import com.hkg.chubby.common.LogIndex;
import com.hkg.chubby.common.ReplicaId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class PaxosReplicaState {
    private final ReplicaId replicaId;
    private final Optional<DurablePaxosStore> store;
    private boolean available = true;
    private Ballot promisedBallot;
    private LogIndex commitIndex = LogIndex.ZERO;
    private final List<CommittedEntry> log = new ArrayList<>();

    public PaxosReplicaState(ReplicaId replicaId) {
        this(replicaId, null);
    }

    public PaxosReplicaState(ReplicaId replicaId, DurablePaxosStore store) {
        this.replicaId = replicaId;
        this.store = Optional.ofNullable(store);
        if (store == null) {
            this.promisedBallot = new Ballot(0, replicaId);
        } else {
            DurablePaxosStore.StoredState state = store.loadState();
            this.promisedBallot = state.promisedBallot();
            this.commitIndex = state.commitIndex();
            for (DurablePaxosStore.StoredLogRecord record : store.loadLog()) {
                CommittedEntry entry = new CommittedEntry(record.index(), record.ballot(), record.command());
                log.add(entry);
                if (entry.index().compareTo(commitIndex) > 0) {
                    commitIndex = entry.index();
                }
            }
            persistState();
        }
    }

    public ReplicaId replicaId() {
        return replicaId;
    }

    public boolean available() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public Ballot promisedBallot() {
        return promisedBallot;
    }

    public boolean promise(Ballot ballot) {
        if (!available || ballot.compareTo(promisedBallot) < 0) {
            return false;
        }
        promisedBallot = ballot;
        persistState();
        return true;
    }

    public void append(CommittedEntry entry) {
        if (!available) {
            throw new IllegalStateException("replica is unavailable");
        }
        log.add(entry);
        commitIndex = entry.index();
        promisedBallot = entry.ballot();
        store.ifPresent(durableStore -> durableStore.append(entry));
        persistState();
    }

    public LogIndex commitIndex() {
        return commitIndex;
    }

    public List<CommittedEntry> log() {
        return List.copyOf(log);
    }

    private void persistState() {
        store.ifPresent(durableStore -> durableStore.saveState(promisedBallot, commitIndex));
    }
}
