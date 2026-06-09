package com.hkg.chubby.paxos;

import com.hkg.chubby.common.Ballot;
import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.ChubbyError;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.ChubbyClock;
import com.hkg.chubby.common.LogIndex;
import com.hkg.chubby.common.PaxosCommand;
import com.hkg.chubby.common.ReplicaId;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;

public final class InMemoryPaxosCell {
    private final ChubbyConfig config;
    private final ChubbyClock clock;
    private final Map<ReplicaId, PaxosReplicaState> replicas = new LinkedHashMap<>();
    private final AtomicLong ballotRound = new AtomicLong();
    private final AtomicLong logIndex = new AtomicLong();
    private ReplicaId master;
    private Ballot masterBallot;
    private long masterLeaseDeadlineMillis;

    public InMemoryPaxosCell(ChubbyConfig config, ChubbyClock clock) {
        this(config, clock, null);
    }

    public InMemoryPaxosCell(ChubbyConfig config, ChubbyClock clock, Path dataDir) {
        this.config = config;
        this.clock = clock;
        config.replicas().forEach(replicaId -> replicas.put(replicaId,
                new PaxosReplicaState(replicaId, dataDir == null ? null : new DurablePaxosStore(replicaId, dataDir))));
        long recoveredIndex = replicas.values().stream()
                .map(PaxosReplicaState::commitIndex)
                .mapToLong(LogIndex::value)
                .max()
                .orElse(0);
        logIndex.set(recoveredIndex);
        long recoveredRound = replicas.values().stream()
                .map(PaxosReplicaState::promisedBallot)
                .mapToLong(Ballot::round)
                .max()
                .orElse(0);
        ballotRound.set(recoveredRound);
        electMaster();
    }

    public synchronized ReplicaId electMaster() {
        ReplicaId candidate = replicas.values().stream()
                .filter(PaxosReplicaState::available)
                .map(PaxosReplicaState::replicaId)
                .min(Comparator.naturalOrder())
                .orElseThrow(() -> new ChubbyException(ChubbyError.NO_QUORUM, "no available replicas for quorum election"));
        Ballot ballot = new Ballot(ballotRound.incrementAndGet(), candidate);
        long promises = replicas.values().stream().filter(replica -> replica.promise(ballot)).count();
        if (promises < config.quorumSize()) {
            throw new ChubbyException(ChubbyError.NO_QUORUM, "could not elect master with quorum");
        }
        master = candidate;
        masterBallot = ballot;
        masterLeaseDeadlineMillis = clock.nowMillis() + config.masterLease().toMillis();
        commit(new PaxosCommand.NoOp("master elected " + candidate.value()));
        return master;
    }

    public synchronized CommittedEntry commit(PaxosCommand command) {
        ensureMaster();
        List<PaxosReplicaState> available = replicas.values().stream()
                .filter(PaxosReplicaState::available)
                .toList();
        if (available.size() < config.quorumSize()) {
            throw new ChubbyException(ChubbyError.NO_QUORUM, "not enough replicas for commit");
        }
        CommittedEntry entry = new CommittedEntry(new LogIndex(logIndex.incrementAndGet()), masterBallot, command);
        available.forEach(replica -> replica.append(entry));
        masterLeaseDeadlineMillis = clock.nowMillis() + config.masterLease().toMillis();
        return entry;
    }

    public synchronized Optional<ReplicaId> currentMaster() {
        return Optional.ofNullable(master);
    }

    public synchronized LogIndex commitIndex() {
        return new LogIndex(logIndex.get());
    }

    public synchronized void setReplicaAvailable(ReplicaId replicaId, boolean available) {
        replica(replicaId).setAvailable(available);
        if (replicaId.equals(master) && !available) {
            master = null;
        }
    }

    public synchronized boolean hasQuorum() {
        return replicas.values().stream().filter(PaxosReplicaState::available).count() >= config.quorumSize();
    }

    public synchronized List<CommittedEntry> committedLog() {
        return replicas.values().stream()
                .max(Comparator.comparing(PaxosReplicaState::commitIndex))
                .map(PaxosReplicaState::log)
                .orElse(List.of());
    }

    public synchronized long masterLeaseDeadlineMillis() {
        return masterLeaseDeadlineMillis;
    }

    private void ensureMaster() {
        if (master == null || !replica(master).available() || clock.nowMillis() > masterLeaseDeadlineMillis) {
            electMaster();
        }
    }

    private PaxosReplicaState replica(ReplicaId replicaId) {
        PaxosReplicaState replica = replicas.get(replicaId);
        if (replica == null) {
            throw new ChubbyException(ChubbyError.INVALID_ARGUMENT, "unknown replica " + replicaId);
        }
        return replica;
    }
}
