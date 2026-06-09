package com.hkg.chubby.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.FakeClock;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.NodeKind;
import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.ReplicaId;
import com.hkg.chubby.common.SessionId;
import com.hkg.chubby.namespace.OpenHandle;
import com.hkg.chubby.session.SessionLease;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class MasterServiceTest {
    @Test
    void mutatesNamespaceThroughCommittedCommands() {
        MasterService service = CellBootstrap.localCell(ChubbyConfig.localDefault(), new FakeClock(0));
        SessionLease session = service.createSession();
        PathName path = new PathName("/cfg");

        service.create(session.sessionId(), path, NodeKind.FILE, new byte[] {1});
        OpenHandle handle = service.open(session.sessionId(), path, 0);
        service.write(session.sessionId(), handle.handleId(), path, new byte[] {2}, service.stat(session.sessionId(), path).version());

        assertThat(service.read(session.sessionId(), path)).containsExactly(2);
        assertThat(service.status().commitIndex().value()).isGreaterThan(3);
    }

    @Test
    void failoverGraceKeepsKnownSessionAlive() {
        FakeClock clock = new FakeClock(0);
        MasterService service = CellBootstrap.localCell(ChubbyConfig.localDefault(), clock);
        SessionId sessionId = service.createSession().sessionId();
        ReplicaId master = service.status().master().orElseThrow();

        clock.advance(Duration.ofSeconds(11));
        service.markReplicaAvailable(master, false);
        service.keepAlive(sessionId);

        assertThat(service.status().failoverGraceActive()).isTrue();
        assertThat(service.status().activeSessionCount()).isEqualTo(1);
    }

    @Test
    void sequencerRejectsPausedOldHolderAfterRegrant() {
        MasterService service = CellBootstrap.localCell(ChubbyConfig.localDefault(), new FakeClock(0));
        SessionLease a = service.createSession();
        SessionLease b = service.createSession();
        PathName path = new PathName("/lock");
        service.create(a.sessionId(), path, NodeKind.FILE, new byte[0]);
        OpenHandle ah = service.open(a.sessionId(), path, 0);
        OpenHandle bh = service.open(b.sessionId(), path, 0);
        service.acquireLock(a.sessionId(), ah.handleId(), path, LockMode.EXCLUSIVE, false);
        String stale = service.getSequencer(a.sessionId(), ah.handleId(), path);
        service.acquireLock(b.sessionId(), bh.handleId(), path, LockMode.EXCLUSIVE, false);
        service.releaseLock(a.sessionId(), ah.handleId(), path);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.verifySequencer(stale))
                .hasMessageContaining("stale");
    }

    @Test
    void writeInvalidatesCachedReadersBeforeMutation() {
        MasterService service = CellBootstrap.localCell(ChubbyConfig.localDefault(), new FakeClock(0));
        SessionLease reader = service.createSession();
        SessionLease writer = service.createSession();
        PathName path = new PathName("/cfg");
        service.create(writer.sessionId(), path, NodeKind.FILE, new byte[] {1});
        OpenHandle writerHandle = service.open(writer.sessionId(), path, 0);
        java.util.concurrent.atomic.AtomicBoolean invalidated = new java.util.concurrent.atomic.AtomicBoolean();
        service.registerInvalidationListener(reader.sessionId(), (invalidatedPath, oldVersion, reason) -> {
            invalidated.set(service.read(reader.sessionId(), invalidatedPath)[0] == 1);
            return true;
        });
        service.read(reader.sessionId(), path);

        service.write(writer.sessionId(), writerHandle.handleId(), path, new byte[] {2}, NodeVersion.ZERO);

        assertThat(invalidated).isTrue();
        assertThat(service.status().invalidationCount()).isEqualTo(1);
        assertThat(service.read(reader.sessionId(), path)).containsExactly(2);
    }

    @Test
    void missedInvalidationAckDisablesCacheForSession() {
        MasterService service = CellBootstrap.localCell(ChubbyConfig.localDefault(), new FakeClock(0));
        SessionLease reader = service.createSession();
        SessionLease writer = service.createSession();
        PathName path = new PathName("/cfg");
        service.create(writer.sessionId(), path, NodeKind.FILE, new byte[] {1});
        OpenHandle writerHandle = service.open(writer.sessionId(), path, 0);
        service.registerInvalidationListener(reader.sessionId(), (invalidatedPath, oldVersion, reason) -> false);
        service.read(reader.sessionId(), path);

        service.write(writer.sessionId(), writerHandle.handleId(), path, new byte[] {2}, NodeVersion.ZERO);

        assertThat(service.cacheDisabled(reader.sessionId())).isTrue();
        assertThat(service.status().missedInvalidationAckCount()).isEqualTo(1);
    }

    @Test
    void reapingExpiredSessionReleasesLock() {
        FakeClock clock = new FakeClock(0);
        MasterService service = CellBootstrap.localCell(ChubbyConfig.localDefault(), clock);
        SessionLease session = service.createSession();
        PathName path = new PathName("/lock");
        service.create(session.sessionId(), path, NodeKind.FILE, new byte[0]);
        OpenHandle handle = service.open(session.sessionId(), path, 0);
        service.acquireLock(session.sessionId(), handle.handleId(), path, LockMode.EXCLUSIVE, false);

        clock.advance(java.time.Duration.ofSeconds(11));
        assertThat(service.reapExpiredSessions()).contains(session.sessionId());

        assertThat(service.namespaceTree().hasLockState(path)).isFalse();
    }
}
