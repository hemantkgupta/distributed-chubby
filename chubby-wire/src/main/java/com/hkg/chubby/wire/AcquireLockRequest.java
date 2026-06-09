package com.hkg.chubby.wire;

import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;

public record AcquireLockRequest(
        SessionId sessionId,
        HandleId handleId,
        PathName path,
        LockMode mode,
        boolean tryOnly,
        int lockDelayMillis,
        int eventMask) {

    public byte[] encodePayload() {
        return new BinaryEncoder()
                .writeSessionId(sessionId)
                .writeHandleId(handleId)
                .writePath(path)
                .writeByte(mode == LockMode.EXCLUSIVE ? 1 : 2)
                .writeBoolean(tryOnly)
                .writeInt(lockDelayMillis)
                .writeInt(eventMask)
                .toByteArray();
    }

    public static AcquireLockRequest decodePayload(byte[] payload) {
        BinaryDecoder decoder = new BinaryDecoder(payload);
        SessionId sessionId = decoder.readSessionId();
        HandleId handleId = decoder.readHandleId();
        PathName path = decoder.readPath();
        int modeTag = decoder.readUnsignedByte();
        LockMode mode = modeTag == 1 ? LockMode.EXCLUSIVE : LockMode.SHARED;
        boolean tryOnly = decoder.readBoolean();
        int lockDelayMillis = decoder.readInt();
        int eventMask = decoder.readInt();
        if (decoder.hasRemaining()) {
            throw new WireException(com.hkg.chubby.common.ChubbyError.INVALID_ARGUMENT, "trailing acquire-lock bytes");
        }
        return new AcquireLockRequest(sessionId, handleId, path, mode, tryOnly, lockDelayMillis, eventMask);
    }
}
