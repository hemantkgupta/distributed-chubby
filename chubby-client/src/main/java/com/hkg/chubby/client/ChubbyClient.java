package com.hkg.chubby.client;

import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.NodeKind;
import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import com.hkg.chubby.common.WatchKind;
import com.hkg.chubby.namespace.NamespaceNode;
import com.hkg.chubby.namespace.OpenHandle;
import com.hkg.chubby.server.LockAcquireResult;
import com.hkg.chubby.server.MasterService;
import com.hkg.chubby.session.SessionLease;
import java.util.HashMap;
import java.util.Map;

public final class ChubbyClient {
    private final MasterService masterService;
    private final Map<PathName, CachedFile> cache = new HashMap<>();
    private SessionId sessionId;

    public ChubbyClient(MasterService masterService) {
        this.masterService = masterService;
    }

    public SessionId startSession() {
        SessionLease lease = masterService.createSession();
        this.sessionId = lease.sessionId();
        masterService.registerInvalidationListener(sessionId, new com.hkg.chubby.server.ClientInvalidationListener() {
            @Override
            public boolean invalidate(PathName path, NodeVersion oldVersion, String reason) {
                cache.remove(path);
                return true;
            }

            @Override
            public void flushAll(String reason) {
                cache.clear();
            }
        });
        return sessionId;
    }

    public void keepAlive() {
        masterService.keepAlive(requireSession());
    }

    public NamespaceNode createFile(PathName path, byte[] data) {
        return masterService.create(requireSession(), path, NodeKind.FILE, data);
    }

    public NamespaceNode createDirectory(PathName path) {
        return masterService.create(requireSession(), path, NodeKind.DIRECTORY, new byte[0]);
    }

    public OpenHandle open(PathName path, int eventMask) {
        return masterService.open(requireSession(), path, eventMask);
    }

    public byte[] read(PathName path) {
        NamespaceNode stat = masterService.stat(requireSession(), path);
        CachedFile cached = cache.get(path);
        if (cached != null && cached.version.equals(stat.version())) {
            return cached.bytes.clone();
        }
        byte[] bytes = masterService.read(requireSession(), path);
        cache.put(path, new CachedFile(stat.version(), bytes));
        return bytes;
    }

    public NodeVersion write(OpenHandle handle, PathName path, byte[] data, NodeVersion expectedVersion) {
        NodeVersion version = masterService.write(requireSession(), handle.handleId(), path, data, expectedVersion);
        cache.remove(path);
        return version;
    }

    public void watch(OpenHandle handle, PathName path, WatchKind kind) {
        masterService.watch(requireSession(), handle.handleId(), path, kind);
    }

    public LockAcquireResult acquire(OpenHandle handle, PathName path, LockMode mode, boolean tryOnly) {
        return masterService.acquireLock(requireSession(), handle.handleId(), path, mode, tryOnly);
    }

    public void release(OpenHandle handle, PathName path) {
        masterService.releaseLock(requireSession(), handle.handleId(), path);
    }

    public String sequencer(OpenHandle handle, PathName path) {
        return masterService.getSequencer(requireSession(), handle.handleId(), path);
    }

    public void close() {
        if (sessionId != null) {
            masterService.closeSession(sessionId);
            sessionId = null;
            cache.clear();
        }
    }

    public SessionId sessionId() {
        return requireSession();
    }

    public int cacheSize() {
        return cache.size();
    }

    private SessionId requireSession() {
        if (sessionId == null) {
            throw new IllegalStateException("session has not been started");
        }
        return sessionId;
    }

    private record CachedFile(NodeVersion version, byte[] bytes) {
        private CachedFile {
            bytes = bytes.clone();
        }
    }
}
