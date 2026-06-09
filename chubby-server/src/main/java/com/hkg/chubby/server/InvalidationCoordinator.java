package com.hkg.chubby.server;

import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class InvalidationCoordinator {
    private final Map<SessionId, Set<PathName>> cachedPathsBySession = new HashMap<>();
    private final Map<SessionId, ClientInvalidationListener> listeners = new HashMap<>();
    private final Set<SessionId> cacheDisabledSessions = new HashSet<>();
    private int invalidationCount;
    private int missedAckCount;

    public synchronized void registerListener(SessionId sessionId, ClientInvalidationListener listener) {
        listeners.put(sessionId, listener);
        cacheDisabledSessions.remove(sessionId);
    }

    public synchronized void unregister(SessionId sessionId) {
        listeners.remove(sessionId);
        cachedPathsBySession.remove(sessionId);
        cacheDisabledSessions.remove(sessionId);
    }

    public synchronized void recordRead(SessionId sessionId, PathName path) {
        if (!cacheDisabledSessions.contains(sessionId)) {
            cachedPathsBySession.computeIfAbsent(sessionId, ignored -> new LinkedHashSet<>()).add(path);
        }
    }

    public synchronized InvalidationBatch invalidate(PathName path, NodeVersion oldVersion, String reason) {
        Set<SessionId> targets = new LinkedHashSet<>();
        for (Map.Entry<SessionId, Set<PathName>> entry : cachedPathsBySession.entrySet()) {
            if (entry.getValue().contains(path)) {
                targets.add(entry.getKey());
            }
        }
        int acked = 0;
        int missed = 0;
        for (SessionId sessionId : targets) {
            ClientInvalidationListener listener = listeners.get(sessionId);
            boolean ok = listener != null && listener.invalidate(path, oldVersion, reason);
            if (ok) {
                acked++;
                Set<PathName> paths = cachedPathsBySession.get(sessionId);
                if (paths != null) {
                    paths.remove(path);
                }
            } else {
                missed++;
                cacheDisabledSessions.add(sessionId);
            }
        }
        invalidationCount += targets.size();
        missedAckCount += missed;
        return new InvalidationBatch(path, targets.size(), acked, missed);
    }

    public synchronized void flushAfterFailover() {
        listeners.forEach((sessionId, listener) -> listener.flushAll("master failover"));
        cachedPathsBySession.clear();
    }

    public synchronized boolean cacheDisabled(SessionId sessionId) {
        return cacheDisabledSessions.contains(sessionId);
    }

    public synchronized int invalidationCount() {
        return invalidationCount;
    }

    public synchronized int missedAckCount() {
        return missedAckCount;
    }

    public record InvalidationBatch(PathName path, int targetCount, int ackedCount, int missedCount) {}
}
