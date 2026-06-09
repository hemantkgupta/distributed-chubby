package com.hkg.chubby.wire;

import com.hkg.chubby.common.ChubbyError;
import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public final class BinaryDecoder {
    private final ByteBuffer buffer;

    public BinaryDecoder(byte[] bytes) {
        this.buffer = ByteBuffer.wrap(bytes);
    }

    public int readUnsignedByte() {
        require(1);
        return buffer.get() & 0xff;
    }

    public boolean readBoolean() {
        int value = readUnsignedByte();
        if (value != 0 && value != 1) {
            throw new WireException(ChubbyError.INVALID_ARGUMENT, "invalid boolean byte " + value);
        }
        return value == 1;
    }

    public int readInt() {
        require(Integer.BYTES);
        return buffer.getInt();
    }

    public long readLong() {
        require(Long.BYTES);
        return buffer.getLong();
    }

    public String readString() {
        require(Short.BYTES);
        int length = buffer.getShort() & 0xffff;
        require(length);
        byte[] bytes = new byte[length];
        buffer.get(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    public byte[] readBytes() {
        int length = readInt();
        if (length < 0 || length > 1024 * 1024) {
            throw new WireException(ChubbyError.LIMIT_EXCEEDED, "invalid byte length " + length);
        }
        require(length);
        byte[] bytes = new byte[length];
        buffer.get(bytes);
        return bytes;
    }

    public SessionId readSessionId() {
        return new SessionId(readLong(), readLong());
    }

    public HandleId readHandleId() {
        return new HandleId(readLong(), readLong());
    }

    public PathName readPath() {
        return new PathName(readString());
    }

    public boolean hasRemaining() {
        return buffer.hasRemaining();
    }

    private void require(int count) {
        if (buffer.remaining() < count) {
            throw new WireException(ChubbyError.INVALID_ARGUMENT, "truncated frame payload");
        }
    }
}
