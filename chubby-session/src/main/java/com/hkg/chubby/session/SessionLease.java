package com.hkg.chubby.session;

import com.hkg.chubby.common.SessionId;

public record SessionLease(
        SessionId sessionId,
        long createdAtMillis,
        long lastRenewedAtMillis,
        long expiresAtMillis,
        SessionState state) {

    public boolean activeAt(long nowMillis) {
        return state == SessionState.ACTIVE && nowMillis <= expiresAtMillis;
    }

    public SessionLease renewed(long nowMillis, long timeoutMillis) {
        return new SessionLease(sessionId, createdAtMillis, nowMillis, nowMillis + timeoutMillis, SessionState.ACTIVE);
    }

    public SessionLease expired() {
        return new SessionLease(sessionId, createdAtMillis, lastRenewedAtMillis, expiresAtMillis, SessionState.EXPIRED);
    }

    public SessionLease closed() {
        return new SessionLease(sessionId, createdAtMillis, lastRenewedAtMillis, expiresAtMillis, SessionState.CLOSED);
    }
}
