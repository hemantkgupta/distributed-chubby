package com.hkg.chubby.wire;

import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public final class BinaryEncoder {
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();

    public BinaryEncoder writeByte(int value) {
        out.write(value & 0xff);
        return this;
    }

    public BinaryEncoder writeBoolean(boolean value) {
        return writeByte(value ? 1 : 0);
    }

    public BinaryEncoder writeInt(int value) {
        out.writeBytes(ByteBuffer.allocate(Integer.BYTES).putInt(value).array());
        return this;
    }

    public BinaryEncoder writeLong(long value) {
        out.writeBytes(ByteBuffer.allocate(Long.BYTES).putLong(value).array());
        return this;
    }

    public BinaryEncoder writeString(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > Short.MAX_VALUE) {
            throw new WireException(com.hkg.chubby.common.ChubbyError.LIMIT_EXCEEDED, "string exceeds 32 KiB");
        }
        out.writeBytes(ByteBuffer.allocate(Short.BYTES).putShort((short) bytes.length).array());
        out.writeBytes(bytes);
        return this;
    }

    public BinaryEncoder writeBytes(byte[] value) {
        if (value.length > 1024 * 1024) {
            throw new WireException(com.hkg.chubby.common.ChubbyError.LIMIT_EXCEEDED, "bytes exceed 1 MiB");
        }
        writeInt(value.length);
        out.writeBytes(value);
        return this;
    }

    public BinaryEncoder writeSessionId(SessionId sessionId) {
        return writeLong(sessionId.highBits()).writeLong(sessionId.lowBits());
    }

    public BinaryEncoder writeHandleId(HandleId handleId) {
        return writeLong(handleId.highBits()).writeLong(handleId.lowBits());
    }

    public BinaryEncoder writePath(PathName path) {
        return writeString(path.value());
    }

    public byte[] toByteArray() {
        return out.toByteArray();
    }
}
