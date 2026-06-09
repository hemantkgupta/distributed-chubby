package com.hkg.chubby.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.SessionId;
import org.junit.jupiter.api.Test;

class SessionTableTest {
    @Test
    void keepAliveRenewsDeadline() {
        SessionTable sessions = new SessionTable(ChubbyConfig.localDefault());
        SessionId sessionId = new SessionId(1, 2);
        sessions.create(sessionId, 0);

        SessionLease renewed = sessions.keepAlive(sessionId, 5_000);

        assertThat(renewed.expiresAtMillis()).isEqualTo(15_000);
    }

    @Test
    void expiresAfterTimeout() {
        SessionTable sessions = new SessionTable(ChubbyConfig.localDefault());
        SessionId sessionId = new SessionId(1, 2);
        sessions.create(sessionId, 0);

        assertThatThrownBy(() -> sessions.requireActive(sessionId, 11_000))
                .isInstanceOf(ChubbyException.class);
    }

    @Test
    void failoverGraceProtectsKnownSession() {
        SessionTable sessions = new SessionTable(ChubbyConfig.localDefault());
        SessionId sessionId = new SessionId(1, 2);
        sessions.create(sessionId, 0);
        sessions.startFailoverGrace(11_000);

        sessions.requireActive(sessionId, 12_000);
        sessions.keepAlive(sessionId, 12_000);

        assertThat(sessions.lease(sessionId).expiresAtMillis()).isEqualTo(22_000);
    }
}
