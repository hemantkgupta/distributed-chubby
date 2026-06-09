package com.hkg.chubby.common;

public sealed interface PaxosCommand permits
        PaxosCommand.NoOp,
        PaxosCommand.CreateSession,
        PaxosCommand.KeepAliveSession,
        PaxosCommand.ExpireSession,
        PaxosCommand.CreateNode,
        PaxosCommand.DeleteNode,
        PaxosCommand.WriteFile,
        PaxosCommand.OpenHandle,
        PaxosCommand.CloseHandle,
        PaxosCommand.AcquireLock,
        PaxosCommand.ReleaseLock,
        PaxosCommand.RegisterWatch {

    record NoOp(String reason) implements PaxosCommand {}
    record CreateSession(SessionId sessionId, long deadlineMillis) implements PaxosCommand {}
    record KeepAliveSession(SessionId sessionId, long deadlineMillis) implements PaxosCommand {}
    record ExpireSession(SessionId sessionId, String reason) implements PaxosCommand {}
    record CreateNode(SessionId sessionId, PathName path, NodeKind kind, byte[] data) implements PaxosCommand {}
    record DeleteNode(SessionId sessionId, PathName path, NodeVersion expectedVersion) implements PaxosCommand {}
    record WriteFile(SessionId sessionId, HandleId handleId, PathName path, byte[] data,
                     NodeVersion expectedVersion) implements PaxosCommand {}
    record OpenHandle(SessionId sessionId, HandleId handleId, PathName path, int eventMask)
            implements PaxosCommand {}
    record CloseHandle(SessionId sessionId, HandleId handleId) implements PaxosCommand {}
    record AcquireLock(SessionId sessionId, HandleId handleId, PathName path, LockMode mode,
                       boolean tryOnly) implements PaxosCommand {}
    record ReleaseLock(SessionId sessionId, HandleId handleId, PathName path) implements PaxosCommand {}
    record RegisterWatch(SessionId sessionId, HandleId handleId, PathName path, WatchKind kind)
            implements PaxosCommand {}
}
