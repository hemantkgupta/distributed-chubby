package com.hkg.chubby.wire;

public record WireMessage(MessageType type, long requestId, int flags, byte[] payload) {
    public WireMessage {
        payload = payload == null ? new byte[0] : payload.clone();
    }

    public byte[] payload() {
        return payload.clone();
    }
}
