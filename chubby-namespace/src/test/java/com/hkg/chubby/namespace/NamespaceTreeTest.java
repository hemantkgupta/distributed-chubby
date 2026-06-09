package com.hkg.chubby.namespace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.NodeKind;
import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class NamespaceTreeTest {
    @Test
    void createsOpensWritesAndReadsFile() {
        NamespaceTree tree = new NamespaceTree(ChubbyConfig.localDefault(), 0);
        SessionId sessionId = new SessionId(1, 2);
        HandleId handleId = new HandleId(3, 4);
        PathName path = new PathName("/cfg");

        tree.createNode(sessionId, path, NodeKind.FILE, "a".getBytes(StandardCharsets.UTF_8), 1);
        tree.openHandle(sessionId, handleId, path, 0, 2);
        NodeVersion version = tree.writeFile(sessionId, handleId, path, "b".getBytes(StandardCharsets.UTF_8), NodeVersion.ZERO, 3);

        assertThat(version.value()).isEqualTo(1);
        assertThat(new String(tree.readFile(path), StandardCharsets.UTF_8)).isEqualTo("b");
    }

    @Test
    void lockWaiterPromotesAfterRelease() {
        NamespaceTree tree = new NamespaceTree(ChubbyConfig.localDefault(), 0);
        PathName path = new PathName("/lock");
        SessionId a = new SessionId(1, 1);
        SessionId b = new SessionId(2, 2);
        HandleId ah = new HandleId(3, 3);
        HandleId bh = new HandleId(4, 4);
        tree.createNode(a, path, NodeKind.FILE, new byte[0], 1);
        tree.openHandle(a, ah, path, 0, 2);
        tree.openHandle(b, bh, path, 0, 2);

        assertThat(tree.acquireLock(a, ah, path, LockMode.EXCLUSIVE, false, 3)).isPresent();
        assertThat(tree.acquireLock(b, bh, path, LockMode.EXCLUSIVE, false, 4)).isEmpty();
        assertThat(tree.releaseLock(a, ah, path, 5)).hasSize(1);

        assertThat(tree.holderCount(path)).isEqualTo(1);
    }

    @Test
    void staleSequencerIsRejectedAfterRegrant() {
        NamespaceTree tree = new NamespaceTree(ChubbyConfig.localDefault(), 0);
        PathName path = new PathName("/lock");
        SessionId a = new SessionId(1, 1);
        SessionId b = new SessionId(2, 2);
        HandleId ah = new HandleId(3, 3);
        HandleId bh = new HandleId(4, 4);
        tree.createNode(a, path, NodeKind.FILE, new byte[0], 1);
        tree.openHandle(a, ah, path, 0, 2);
        tree.openHandle(b, bh, path, 0, 2);
        tree.acquireLock(a, ah, path, LockMode.EXCLUSIVE, false, 3);
        String stale = tree.getSequencer(ChubbyConfig.localDefault().cellId(), a, ah, path, 4);
        tree.acquireLock(b, bh, path, LockMode.EXCLUSIVE, false, 5);
        tree.releaseLock(a, ah, path, 6);

        assertThatThrownBy(() -> tree.verifySequencer(ChubbyConfig.localDefault().cellId(), stale))
                .isInstanceOf(ChubbyException.class)
                .hasMessageContaining("stale");
    }

    @Test
    void deleteRejectsLockedPath() {
        NamespaceTree tree = new NamespaceTree(ChubbyConfig.localDefault(), 0);
        PathName path = new PathName("/lock");
        SessionId sessionId = new SessionId(1, 1);
        HandleId handleId = new HandleId(2, 2);
        tree.createNode(sessionId, path, NodeKind.FILE, new byte[0], 1);
        tree.openHandle(sessionId, handleId, path, 0, 2);
        tree.acquireLock(sessionId, handleId, path, LockMode.EXCLUSIVE, false, 3);

        assertThatThrownBy(() -> tree.deleteNode(sessionId, path, NodeVersion.ZERO, 4))
                .isInstanceOf(ChubbyException.class)
                .hasMessageContaining("locked");
    }

    @Test
    void sessionExpiryCleansHandlesAndLocks() {
        NamespaceTree tree = new NamespaceTree(ChubbyConfig.localDefault(), 0);
        PathName path = new PathName("/lock");
        SessionId sessionId = new SessionId(1, 1);
        HandleId handleId = new HandleId(2, 2);
        tree.createNode(sessionId, path, NodeKind.FILE, new byte[0], 1);
        tree.openHandle(sessionId, handleId, path, 0, 2);
        tree.acquireLock(sessionId, handleId, path, LockMode.EXCLUSIVE, false, 3);

        tree.expireSession(sessionId, 4);

        assertThat(tree.handleCount()).isZero();
        assertThat(tree.hasLockState(path)).isFalse();
    }
}
