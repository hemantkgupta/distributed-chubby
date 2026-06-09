package com.hkg.chubby.namespace;

import com.hkg.chubby.common.CellId;
import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.ChubbyError;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.NodeKind;
import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import com.hkg.chubby.common.WatchKind;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class NamespaceTree {
    private final ChubbyConfig config;
    private final Map<PathName, NamespaceNode> nodesByPath = new LinkedHashMap<>();
    private final Map<HandleId, OpenHandle> handlesById = new LinkedHashMap<>();
    private final LockTable lockTable = new LockTable();
    private final WatchRegistry watchRegistry = new WatchRegistry();

    public NamespaceTree(ChubbyConfig config, long nowMillis) {
        this.config = config;
        nodesByPath.put(PathName.ROOT, NamespaceNode.root(nowMillis));
    }

    public synchronized NamespaceNode createNode(SessionId sessionId, PathName path, NodeKind kind, byte[] data, long nowMillis) {
        if (nodesByPath.containsKey(path)) {
            throw new ChubbyException(ChubbyError.ALREADY_EXISTS, "path already exists: " + path);
        }
        if (kind == NodeKind.FILE && data.length > config.maxFileBytes()) {
            throw new ChubbyException(ChubbyError.LIMIT_EXCEEDED, "file too large: " + path);
        }
        NamespaceNode parent = requireDirectory(path.parent());
        if (parent.childNames().size() >= config.maxChildrenPerDirectory()) {
            throw new ChubbyException(ChubbyError.LIMIT_EXCEEDED, "directory child limit exceeded: " + parent.path());
        }
        NamespaceNode node = new NamespaceNode(
                path,
                kind,
                Optional.of(path.parent()),
                NodeVersion.ZERO,
                nowMillis,
                nowMillis,
                kind == NodeKind.FILE ? data : new byte[0],
                Map.of(),
                Set.of());
        nodesByPath.put(path, node);
        nodesByPath.put(parent.path(), parent.withAddedChild(path.name(), nowMillis));
        return node;
    }

    public synchronized NodeVersion deleteNode(SessionId sessionId, PathName path, NodeVersion expectedVersion, long nowMillis) {
        if (path.equals(PathName.ROOT)) {
            throw new ChubbyException(ChubbyError.INVALID_ARGUMENT, "cannot delete root");
        }
        NamespaceNode node = requireNode(path);
        checkVersion(node, expectedVersion);
        if (!node.childNames().isEmpty()) {
            throw new ChubbyException(ChubbyError.INVALID_ARGUMENT, "directory is not empty: " + path);
        }
        if (lockTable.hasState(path)) {
            throw new ChubbyException(ChubbyError.LOCK_BUSY, "cannot delete locked path: " + path);
        }
        NamespaceNode parent = requireDirectory(path.parent());
        nodesByPath.remove(path);
        nodesByPath.put(parent.path(), parent.withRemovedChild(path.name(), nowMillis));
        watchRegistry.fire(path, WatchKind.METADATA, node.version(), "deleted");
        return node.version();
    }

    public synchronized OpenHandle openHandle(SessionId sessionId, HandleId handleId, PathName path, int eventMask, long nowMillis) {
        requireNode(path);
        OpenHandle handle = new OpenHandle(sessionId, handleId, path, eventMask, nowMillis);
        handlesById.put(handleId, handle);
        return handle;
    }

    public synchronized void closeHandle(SessionId sessionId, HandleId handleId) {
        OpenHandle handle = requireHandle(sessionId, handleId);
        handlesById.remove(handle.handleId());
    }

    public synchronized byte[] readFile(PathName path) {
        NamespaceNode node = requireNode(path);
        if (node.kind() != NodeKind.FILE) {
            throw new ChubbyException(ChubbyError.NOT_FILE, "not a file: " + path);
        }
        return node.data();
    }

    public synchronized NamespaceNode stat(PathName path) {
        return requireNode(path);
    }

    public synchronized NodeVersion writeFile(
            SessionId sessionId,
            HandleId handleId,
            PathName path,
            byte[] data,
            NodeVersion expectedVersion,
            long nowMillis) {
        requireHandleForPath(sessionId, handleId, path);
        if (data.length > config.maxFileBytes()) {
            throw new ChubbyException(ChubbyError.LIMIT_EXCEEDED, "file too large: " + path);
        }
        NamespaceNode node = requireNode(path);
        if (node.kind() != NodeKind.FILE) {
            throw new ChubbyException(ChubbyError.NOT_FILE, "not a file: " + path);
        }
        checkVersion(node, expectedVersion);
        NamespaceNode updated = node.withData(data, nowMillis);
        nodesByPath.put(path, updated);
        watchRegistry.fire(path, WatchKind.DATA, updated.version(), "data changed");
        return updated.version();
    }

    public synchronized void registerWatch(SessionId sessionId, HandleId handleId, PathName path, WatchKind kind) {
        requireHandleForPath(sessionId, handleId, path);
        watchRegistry.register(sessionId, handleId, path, kind);
    }

    public synchronized Optional<LockGrant> acquireLock(
            SessionId sessionId,
            HandleId handleId,
            PathName path,
            LockMode mode,
            boolean tryOnly,
            long nowMillis) {
        requireHandleForPath(sessionId, handleId, path);
        Optional<LockGrant> grant = lockTable.acquire(sessionId, handleId, path, mode, tryOnly, nowMillis);
        grant.ifPresent(value -> watchRegistry.fire(path, WatchKind.LOCK, stat(path).version(), "lock granted"));
        return grant;
    }

    public synchronized List<LockGrant> releaseLock(SessionId sessionId, HandleId handleId, PathName path, long nowMillis) {
        requireHandleForPath(sessionId, handleId, path);
        List<LockGrant> grants = lockTable.release(sessionId, handleId, path, nowMillis);
        watchRegistry.fire(path, WatchKind.LOCK, stat(path).version(), "lock released");
        return grants;
    }

    public synchronized String getSequencer(CellId cellId, SessionId sessionId, HandleId handleId, PathName path, long nowMillis) {
        LockGrant holder = lockTable.holder(path, sessionId, handleId)
                .orElseThrow(() -> new ChubbyException(ChubbyError.WRONG_OWNER, "session does not hold lock: " + path));
        return SequencerCodec.encode(new Sequencer(cellId, path, holder.mode(), holder.generation(),
                sessionId, handleId, nowMillis));
    }

    public synchronized void verifySequencer(CellId cellId, String encoded) {
        Sequencer sequencer = SequencerCodec.decode(encoded);
        if (!sequencer.cellId().equals(cellId) || !lockTable.generationIsCurrent(sequencer.path(), sequencer.generation())) {
            throw new ChubbyException(ChubbyError.STALE_SEQUENCER, "stale sequencer for " + sequencer.path());
        }
    }

    public synchronized List<LockGrant> expireSession(SessionId sessionId, long nowMillis) {
        handlesById.entrySet().removeIf(entry -> entry.getValue().sessionId().equals(sessionId));
        watchRegistry.removeSession(sessionId);
        return lockTable.expireSession(sessionId, nowMillis);
    }

    public synchronized int nodeCount() {
        return nodesByPath.size();
    }

    public synchronized int handleCount() {
        return handlesById.size();
    }

    public synchronized List<PathName> paths() {
        return new ArrayList<>(nodesByPath.keySet());
    }

    public synchronized int holderCount(PathName path) {
        return lockTable.holderCount(path);
    }

    public synchronized boolean hasLockState(PathName path) {
        return lockTable.hasState(path);
    }

    private NamespaceNode requireNode(PathName path) {
        NamespaceNode node = nodesByPath.get(path);
        if (node == null) {
            throw new ChubbyException(ChubbyError.NOT_FOUND, "path not found: " + path);
        }
        return node;
    }

    private NamespaceNode requireDirectory(PathName path) {
        NamespaceNode node = requireNode(path);
        if (node.kind() != NodeKind.DIRECTORY) {
            throw new ChubbyException(ChubbyError.NOT_DIRECTORY, "not a directory: " + path);
        }
        return node;
    }

    private OpenHandle requireHandle(SessionId sessionId, HandleId handleId) {
        OpenHandle handle = handlesById.get(handleId);
        if (handle == null || !handle.sessionId().equals(sessionId)) {
            throw new ChubbyException(ChubbyError.WRONG_OWNER, "handle does not belong to session");
        }
        return handle;
    }

    private void requireHandleForPath(SessionId sessionId, HandleId handleId, PathName path) {
        OpenHandle handle = requireHandle(sessionId, handleId);
        if (!handle.path().equals(path)) {
            throw new ChubbyException(ChubbyError.WRONG_OWNER, "handle path mismatch");
        }
    }

    private void checkVersion(NamespaceNode node, NodeVersion expectedVersion) {
        if (!node.version().equals(expectedVersion)) {
            throw new ChubbyException(ChubbyError.VERSION_CONFLICT, "expected " + expectedVersion + " but was " + node.version());
        }
    }
}
