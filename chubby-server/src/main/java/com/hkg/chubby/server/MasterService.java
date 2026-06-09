package com.hkg.chubby.server;

import com.hkg.chubby.common.ChubbyClock;
import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.ChubbyError;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.NodeKind;
import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.PaxosCommand;
import com.hkg.chubby.common.ReplicaId;
import com.hkg.chubby.common.SessionId;
import com.hkg.chubby.common.WatchKind;
import com.hkg.chubby.namespace.LockGrant;
import com.hkg.chubby.namespace.NamespaceNode;
import com.hkg.chubby.namespace.NamespaceTree;
import com.hkg.chubby.namespace.OpenHandle;
import com.hkg.chubby.paxos.InMemoryPaxosCell;
import com.hkg.chubby.session.SessionLease;
import com.hkg.chubby.session.SessionTable;
import java.util.List;

public final class MasterService {
    private final ChubbyConfig config;
    private final ChubbyClock clock;
    private final InMemoryPaxosCell paxosCell;
    private final NamespaceTree namespaceTree;
    private final SessionTable sessionTable;
    private final InvalidationCoordinator invalidationCoordinator = new InvalidationCoordinator();

    public MasterService(ChubbyConfig config, ChubbyClock clock, InMemoryPaxosCell paxosCell) {
        this.config = config;
        this.clock = clock;
        this.paxosCell = paxosCell;
        this.namespaceTree = new NamespaceTree(config, clock.nowMillis());
        this.sessionTable = new SessionTable(config);
    }

    public synchronized SessionLease createSession() {
        long now = clock.nowMillis();
        SessionId sessionId = SessionId.random();
        long deadline = now + config.sessionTimeout().toMillis();
        paxosCell.commit(new PaxosCommand.CreateSession(sessionId, deadline));
        return sessionTable.create(sessionId, now);
    }

    public synchronized SessionLease keepAlive(SessionId sessionId) {
        long now = clock.nowMillis();
        long deadline = now + config.sessionTimeout().toMillis();
        paxosCell.commit(new PaxosCommand.KeepAliveSession(sessionId, deadline));
        return sessionTable.keepAlive(sessionId, now);
    }

    public synchronized NamespaceNode create(SessionId sessionId, PathName path, NodeKind kind, byte[] data) {
        long now = clock.nowMillis();
        sessionTable.requireActive(sessionId, now);
        paxosCell.commit(new PaxosCommand.CreateNode(sessionId, path, kind, data));
        return namespaceTree.createNode(sessionId, path, kind, data, now);
    }

    public synchronized NodeVersion delete(SessionId sessionId, PathName path, NodeVersion expectedVersion) {
        long now = clock.nowMillis();
        sessionTable.requireActive(sessionId, now);
        NodeVersion oldVersion = namespaceTree.stat(path).version();
        invalidationCoordinator.invalidate(path, oldVersion, "delete");
        paxosCell.commit(new PaxosCommand.DeleteNode(sessionId, path, expectedVersion));
        return namespaceTree.deleteNode(sessionId, path, expectedVersion, now);
    }

    public synchronized OpenHandle open(SessionId sessionId, PathName path, int eventMask) {
        long now = clock.nowMillis();
        sessionTable.requireActive(sessionId, now);
        HandleId handleId = HandleId.random();
        paxosCell.commit(new PaxosCommand.OpenHandle(sessionId, handleId, path, eventMask));
        return namespaceTree.openHandle(sessionId, handleId, path, eventMask, now);
    }

    public synchronized void close(SessionId sessionId, HandleId handleId) {
        long now = clock.nowMillis();
        sessionTable.requireActive(sessionId, now);
        paxosCell.commit(new PaxosCommand.CloseHandle(sessionId, handleId));
        namespaceTree.closeHandle(sessionId, handleId);
    }

    public synchronized byte[] read(SessionId sessionId, PathName path) {
        sessionTable.requireActive(sessionId, clock.nowMillis());
        byte[] bytes = namespaceTree.readFile(path);
        invalidationCoordinator.recordRead(sessionId, path);
        return bytes;
    }

    public synchronized NamespaceNode stat(SessionId sessionId, PathName path) {
        sessionTable.requireActive(sessionId, clock.nowMillis());
        return namespaceTree.stat(path);
    }

    public synchronized NodeVersion write(
            SessionId sessionId,
            HandleId handleId,
            PathName path,
            byte[] data,
            NodeVersion expectedVersion) {
        long now = clock.nowMillis();
        sessionTable.requireActive(sessionId, now);
        NodeVersion oldVersion = namespaceTree.stat(path).version();
        invalidationCoordinator.invalidate(path, oldVersion, "write");
        paxosCell.commit(new PaxosCommand.WriteFile(sessionId, handleId, path, data, expectedVersion));
        return namespaceTree.writeFile(sessionId, handleId, path, data, expectedVersion, now);
    }

    public synchronized void watch(SessionId sessionId, HandleId handleId, PathName path, WatchKind kind) {
        long now = clock.nowMillis();
        sessionTable.requireActive(sessionId, now);
        paxosCell.commit(new PaxosCommand.RegisterWatch(sessionId, handleId, path, kind));
        namespaceTree.registerWatch(sessionId, handleId, path, kind);
    }

    public synchronized LockAcquireResult acquireLock(
            SessionId sessionId,
            HandleId handleId,
            PathName path,
            LockMode mode,
            boolean tryOnly) {
        long now = clock.nowMillis();
        sessionTable.requireActive(sessionId, now);
        paxosCell.commit(new PaxosCommand.AcquireLock(sessionId, handleId, path, mode, tryOnly));
        return namespaceTree.acquireLock(sessionId, handleId, path, mode, tryOnly, now)
                .map(LockAcquireResult::acquired)
                .orElseGet(LockAcquireResult::queued);
    }

    public synchronized List<LockGrant> releaseLock(SessionId sessionId, HandleId handleId, PathName path) {
        long now = clock.nowMillis();
        sessionTable.requireActive(sessionId, now);
        paxosCell.commit(new PaxosCommand.ReleaseLock(sessionId, handleId, path));
        return namespaceTree.releaseLock(sessionId, handleId, path, now);
    }

    public synchronized String getSequencer(SessionId sessionId, HandleId handleId, PathName path) {
        long now = clock.nowMillis();
        sessionTable.requireActive(sessionId, now);
        return namespaceTree.getSequencer(config.cellId(), sessionId, handleId, path, now);
    }

    public synchronized void verifySequencer(String sequencer) {
        namespaceTree.verifySequencer(config.cellId(), sequencer);
    }

    public synchronized List<SessionId> reapExpiredSessions() {
        long now = clock.nowMillis();
        List<SessionId> expired = sessionTable.expireDeadSessions(now);
        for (SessionId sessionId : expired) {
            paxosCell.commit(new PaxosCommand.ExpireSession(sessionId, "lease expired"));
            namespaceTree.expireSession(sessionId, now);
        }
        return expired;
    }

    public synchronized void closeSession(SessionId sessionId) {
        long now = clock.nowMillis();
        paxosCell.commit(new PaxosCommand.ExpireSession(sessionId, "closed"));
        sessionTable.close(sessionId);
        namespaceTree.expireSession(sessionId, now);
    }

    public synchronized void markReplicaAvailable(ReplicaId replicaId, boolean available) {
        boolean wasMaster = paxosCell.currentMaster().filter(replicaId::equals).isPresent();
        paxosCell.setReplicaAvailable(replicaId, available);
        if (wasMaster && !available) {
            sessionTable.startFailoverGrace(clock.nowMillis());
            try {
                paxosCell.electMaster();
            } catch (ChubbyException e) {
                if (e.error() != ChubbyError.NO_QUORUM) {
                    throw e;
                }
            }
            invalidationCoordinator.flushAfterFailover();
        }
    }

    public synchronized void registerInvalidationListener(SessionId sessionId, ClientInvalidationListener listener) {
        sessionTable.requireActive(sessionId, clock.nowMillis());
        invalidationCoordinator.registerListener(sessionId, listener);
    }

    public synchronized boolean cacheDisabled(SessionId sessionId) {
        return invalidationCoordinator.cacheDisabled(sessionId);
    }

    public synchronized CellStatus status() {
        long now = clock.nowMillis();
        sessionTable.finishGraceIfElapsed(now);
        return new CellStatus(
                paxosCell.currentMaster(),
                paxosCell.hasQuorum(),
                paxosCell.commitIndex(),
                namespaceTree.nodeCount(),
                namespaceTree.handleCount(),
                sessionTable.activeCount(now),
                sessionTable.graceActive(),
                invalidationCoordinator.invalidationCount(),
                invalidationCoordinator.missedAckCount());
    }

    public NamespaceTree namespaceTree() {
        return namespaceTree;
    }

    public SessionTable sessionTable() {
        return sessionTable;
    }
}
