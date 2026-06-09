package com.hkg.chubby.wire;

import com.hkg.chubby.common.ChubbyError;
import java.nio.ByteBuffer;

public final class FrameCodec {
    public static final int HEADER_BYTES_AFTER_LENGTH = 1 + Long.BYTES + Integer.BYTES;

    private FrameCodec() {
    }

    public static byte[] encode(WireMessage message) {
        byte[] payload = message.payload();
        int frameLength = HEADER_BYTES_AFTER_LENGTH + payload.length;
        ByteBuffer buffer = ByteBuffer.allocate(Integer.BYTES + frameLength);
        buffer.putInt(frameLength);
        buffer.put((byte) message.type().tag());
        buffer.putLong(message.requestId());
        buffer.putInt(message.flags());
        buffer.put(payload);
        return buffer.array();
    }

    public static WireMessage decode(byte[] frame) {
        if (frame.length < Integer.BYTES + HEADER_BYTES_AFTER_LENGTH) {
            throw new WireException(ChubbyError.INVALID_ARGUMENT, "frame too short");
        }
        ByteBuffer buffer = ByteBuffer.wrap(frame);
        int frameLength = buffer.getInt();
        if (frameLength != frame.length - Integer.BYTES) {
            throw new WireException(ChubbyError.INVALID_ARGUMENT, "frame length mismatch");
        }
        MessageType type = MessageType.fromTag(buffer.get() & 0xff);
        long requestId = buffer.getLong();
        int flags = buffer.getInt();
        byte[] payload = new byte[buffer.remaining()];
        buffer.get(payload);
        return new WireMessage(type, requestId, flags, payload);
    }
}
