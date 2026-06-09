package com.hkg.chubby.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import org.junit.jupiter.api.Test;

class FrameCodecTest {
    @Test
    void frameRoundTripPreservesHeaderAndPayload() {
        WireMessage original = new WireMessage(MessageType.READ_REQUEST, 42, 2, new byte[] {1, 2, 3});

        WireMessage decoded = FrameCodec.decode(FrameCodec.encode(original));

        assertThat(decoded.type()).isEqualTo(MessageType.READ_REQUEST);
        assertThat(decoded.requestId()).isEqualTo(42);
        assertThat(decoded.flags()).isEqualTo(2);
        assertThat(decoded.payload()).containsExactly(1, 2, 3);
    }

    @Test
    void acquireLockPayloadRoundTrips() {
        AcquireLockRequest request = new AcquireLockRequest(
                new SessionId(1, 2),
                new HandleId(3, 4),
                new PathName("/locks/job"),
                LockMode.EXCLUSIVE,
                false,
                250,
                7);

        AcquireLockRequest decoded = AcquireLockRequest.decodePayload(request.encodePayload());

        assertThat(decoded).isEqualTo(request);
    }

    @Test
    void rejectsLengthMismatch() {
        byte[] frame = FrameCodec.encode(new WireMessage(MessageType.READ_REQUEST, 1, 0, new byte[0]));
        frame[3] = 1;

        assertThatThrownBy(() -> FrameCodec.decode(frame))
                .isInstanceOf(WireException.class);
    }

    @Test
    void rejectsUnknownMessageType() {
        byte[] frame = FrameCodec.encode(new WireMessage(MessageType.READ_REQUEST, 1, 0, new byte[0]));
        frame[4] = 0x55;

        assertThatThrownBy(() -> FrameCodec.decode(frame))
                .isInstanceOf(WireException.class)
                .hasMessageContaining("unknown");
    }
}
