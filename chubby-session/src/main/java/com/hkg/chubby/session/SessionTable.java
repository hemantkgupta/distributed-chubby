package com.hkg.chubby.session;

import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.ChubbyError;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.SessionId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SessionTable {
    private final ChubbyConfig config;
    private final Map<SessionId, SessionLease> sessions = new LinkedHashMap<>();
    private boolean masterFailoverGraceActive;
    private long graceDeadlineMillis;

    public SessionTable(ChubbyConfig config) {
        this.config = config;
    }

    public synchronized SessionLease create(SessionId sessionId, long nowMillis) {
        SessionLease lease = new SessionLease(
                sessionId,
                nowMillis,
                nowMillis,
                nowMillis + config.sessionTimeout().toMillis(),
                SessionState.ACTIVE);
        sessions.put(sessionId, lease);
        return lease;
    }

    public synchronized SessionLease keepAlive(SessionId sessionId, long nowMillis) {
        SessionLease lease = sessions.get(sessionId);
        if (lease == null || lease.state() != SessionState.ACTIVE) {
            throw new ChubbyException(ChubbyError.SESSION_EXPIRED, "session is not active: " + sessionId);
        }
        if (nowMillis > lease.expiresAtMillis() && !withinGrace(nowMillis)) {
            SessionLease expired = lease.expired();
            sessions.put(sessionId, expired);
            throw new ChubbyException(ChubbyError.SESSION_EXPIRED, "session expired: " + sessionId);
        }
        SessionLease renewed = lease.renewed(nowMillis, config.sessionTimeout().toMillis());
        sessions.put(sessionId, renewed);
        return renewed;
    }

    public synchronized void requireActive(SessionId sessionId, long nowMillis) {
        SessionLease lease = sessions.get(sessionId);
        if (lease == null || lease.state() != SessionState.ACTIVE) {
            throw new ChubbyException(ChubbyError.SESSION_EXPIRED, "session is not active: " + sessionId);
        }
        if (nowMillis > lease.expiresAtMillis() && !withinGrace(nowMillis)) {
            sessions.put(sessionId, lease.expired());
            throw new ChubbyException(ChubbyError.SESSION_EXPIRED, "session expired: " + sessionId);
        }
    }

    public synchronized List<SessionId> expireDeadSessions(long nowMillis) {
        List<SessionId> expired = new ArrayList<>();
        if (withinGrace(nowMillis)) {
            return expired;
        }
        for (Map.Entry<SessionId, SessionLease> entry : sessions.entrySet()) {
            SessionLease lease = entry.getValue();
            if (lease.state() == SessionState.ACTIVE && nowMillis > lease.expiresAtMillis()) {
                entry.setValue(lease.expired());
                expired.add(entry.getKey());
            }
        }
        return expired;
    }

    public synchronized void close(SessionId sessionId) {
        SessionLease lease = sessions.get(sessionId);
        if (lease != null) {
            sessions.put(sessionId, lease.closed());
        }
    }

    public synchronized void startFailoverGrace(long nowMillis) {
        masterFailoverGraceActive = true;
        graceDeadlineMillis = nowMillis + config.sessionGraceAfterMasterFailover().toMillis();
    }

    public synchronized void finishGraceIfElapsed(long nowMillis) {
        if (masterFailoverGraceActive && nowMillis > graceDeadlineMillis) {
            masterFailoverGraceActive = false;
        }
    }

    public synchronized boolean graceActive() {
        return masterFailoverGraceActive;
    }

    public synchronized int activeCount(long nowMillis) {
        return (int) sessions.values().stream().filter(lease -> lease.activeAt(nowMillis)).count();
    }

    public synchronized SessionLease lease(SessionId sessionId) {
        SessionLease lease = sessions.get(sessionId);
        if (lease == null) {
            throw new ChubbyException(ChubbyError.SESSION_EXPIRED, "unknown session: " + sessionId);
        }
        return lease;
    }

    private boolean withinGrace(long nowMillis) {
        finishGraceIfElapsed(nowMillis);
        return masterFailoverGraceActive;
    }
}
