package com.hkg.chubby.namespace;

import com.hkg.chubby.common.ChubbyError;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockGeneration;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class LockTable {
    private final Map<PathName, LockState> states = new HashMap<>();

    public synchronized Optional<LockGrant> acquire(
            SessionId sessionId,
            HandleId handleId,
            PathName path,
            LockMode requestedMode,
            boolean tryOnly,
            long nowMillis) {
        if (requestedMode == LockMode.NONE) {
            throw new ChubbyException(ChubbyError.INVALID_ARGUMENT, "cannot acquire NONE lock");
        }
        LockState state = states.computeIfAbsent(path, ignored -> new LockState(path));
        if (state.canGrant(requestedMode)) {
            return Optional.of(state.grant(sessionId, handleId, requestedMode, nowMillis));
        }
        if (tryOnly) {
            throw new ChubbyException(ChubbyError.LOCK_BUSY, "lock is busy: " + path);
        }
        state.enqueue(sessionId, handleId, requestedMode, nowMillis);
        return Optional.empty();
    }

    public synchronized List<LockGrant> release(SessionId sessionId, HandleId handleId, PathName path, long nowMillis) {
        LockState state = existing(path);
        if (!state.removeHolder(sessionId, handleId)) {
            throw new ChubbyException(ChubbyError.WRONG_OWNER, "session does not hold lock: " + path);
        }
        List<LockGrant> grants = state.promote(nowMillis);
        if (state.empty()) {
            states.remove(path);
        }
        return grants;
    }

    public synchronized List<LockGrant> expireSession(SessionId sessionId, long nowMillis) {
        List<LockGrant> promoted = new ArrayList<>();
        List<PathName> removable = new ArrayList<>();
        for (LockState state : states.values()) {
            state.removeSession(sessionId);
            promoted.addAll(state.promote(nowMillis));
            if (state.empty()) {
                removable.add(state.path);
            }
        }
        removable.forEach(states::remove);
        return promoted;
    }

    public synchronized Optional<LockGrant> holder(PathName path, SessionId sessionId, HandleId handleId) {
        LockState state = states.get(path);
        return state == null ? Optional.empty() : state.holder(sessionId, handleId);
    }

    public synchronized boolean generationIsCurrent(PathName path, LockGeneration generation) {
        LockState state = states.get(path);
        return state != null && state.holders.stream().anyMatch(holder -> holder.generation().equals(generation));
    }

    public synchronized boolean hasState(PathName path) {
        return states.containsKey(path);
    }

    public synchronized int holderCount(PathName path) {
        LockState state = states.get(path);
        return state == null ? 0 : state.holders.size();
    }

    private LockState existing(PathName path) {
        LockState state = states.get(path);
        if (state == null) {
            throw new ChubbyException(ChubbyError.NOT_FOUND, "lock is not held: " + path);
        }
        return state;
    }

    private static final class LockState {
        private final PathName path;
        private final List<LockGrant> holders = new ArrayList<>();
        private final ArrayDeque<LockWaiter> waiters = new ArrayDeque<>();
        private LockGeneration generation = LockGeneration.ZERO;

        private LockState(PathName path) {
            this.path = path;
        }

        private boolean canGrant(LockMode requested) {
            if (holders.isEmpty() && waiters.isEmpty()) {
                return true;
            }
            if (requested != LockMode.SHARED || waiters.stream().anyMatch(waiter -> waiter.mode == LockMode.EXCLUSIVE)) {
                return false;
            }
            return holders.stream().allMatch(holder -> holder.mode() == LockMode.SHARED);
        }

        private LockGrant grant(SessionId sessionId, HandleId handleId, LockMode mode, long nowMillis) {
            generation = generation.next();
            LockGrant grant = new LockGrant(path, sessionId, handleId, mode, generation, nowMillis);
            holders.add(grant);
            return grant;
        }

        private void enqueue(SessionId sessionId, HandleId handleId, LockMode mode, long nowMillis) {
            boolean alreadyQueued = waiters.stream()
                    .anyMatch(waiter -> waiter.sessionId.equals(sessionId) && waiter.handleId.equals(handleId));
            if (!alreadyQueued) {
                waiters.addLast(new LockWaiter(sessionId, handleId, mode, nowMillis));
            }
        }

        private boolean removeHolder(SessionId sessionId, HandleId handleId) {
            return holders.removeIf(holder -> holder.sessionId().equals(sessionId) && holder.handleId().equals(handleId));
        }

        private void removeSession(SessionId sessionId) {
            holders.removeIf(holder -> holder.sessionId().equals(sessionId));
            waiters.removeIf(waiter -> waiter.sessionId.equals(sessionId));
        }

        private List<LockGrant> promote(long nowMillis) {
            List<LockGrant> grants = new ArrayList<>();
            if (!holders.isEmpty() || waiters.isEmpty()) {
                return grants;
            }
            LockWaiter first = waiters.removeFirst();
            grants.add(grant(first.sessionId, first.handleId, first.mode, nowMillis));
            if (first.mode == LockMode.SHARED) {
                while (!waiters.isEmpty() && waiters.peekFirst().mode == LockMode.SHARED) {
                    LockWaiter shared = waiters.removeFirst();
                    grants.add(grant(shared.sessionId, shared.handleId, shared.mode, nowMillis));
                }
            }
            return grants;
        }

        private Optional<LockGrant> holder(SessionId sessionId, HandleId handleId) {
            return holders.stream()
                    .filter(holder -> holder.sessionId().equals(sessionId) && holder.handleId().equals(handleId))
                    .findFirst();
        }

        private boolean empty() {
            return holders.isEmpty() && waiters.isEmpty();
        }
    }

    private record LockWaiter(SessionId sessionId, HandleId handleId, LockMode mode, long enqueuedAtMillis) {}
}
