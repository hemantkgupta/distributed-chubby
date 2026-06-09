package com.hkg.chubby.wire;

import com.hkg.chubby.common.ChubbyError;
import java.util.Arrays;

public enum MessageType {
    OPEN_REQUEST(0x01),
    CLOSE_REQUEST(0x02),
    CREATE_REQUEST(0x03),
    DELETE_REQUEST(0x04),
    READ_REQUEST(0x05),
    WRITE_REQUEST(0x06),
    ACQUIRE_LOCK_REQUEST(0x07),
    RELEASE_LOCK_REQUEST(0x08),
    GET_SEQUENCER_REQUEST(0x09),
    VERIFY_SEQUENCER_REQUEST(0x0A),
    KEEP_ALIVE_REQUEST(0x0B),
    WATCH_REQUEST(0x0C),
    OPEN_RESPONSE(0x41),
    MUTATION_RESPONSE(0x42),
    READ_RESPONSE(0x43),
    LOCK_RESPONSE(0x44),
    SEQUENCER_RESPONSE(0x45),
    KEEP_ALIVE_RESPONSE(0x46),
    WATCH_EVENT(0x47),
    INVALIDATE_CACHE(0x48),
    SESSION_EXPIRED(0x49),
    PREPARE_REQUEST(0x81),
    PREPARE_RESPONSE(0x82),
    ACCEPT_REQUEST(0x83),
    ACCEPT_RESPONSE(0x84),
    COMMIT_NOTICE(0x85),
    SNAPSHOT_CHUNK(0x86),
    MASTER_HEARTBEAT(0x87),
    CELL_STATUS_REQUEST(0xC1),
    CELL_STATUS_RESPONSE(0xC2),
    DUMP_NAMESPACE_REQUEST(0xC3),
    DUMP_NAMESPACE_RESPONSE(0xC4);

    private final int tag;

    MessageType(int tag) {
        this.tag = tag;
    }

    public int tag() {
        return tag;
    }

    public static MessageType fromTag(int tag) {
        return Arrays.stream(values())
                .filter(type -> type.tag == tag)
                .findFirst()
                .orElseThrow(() -> new WireException(ChubbyError.INVALID_ARGUMENT, "unknown message type tag " + tag));
    }
}
