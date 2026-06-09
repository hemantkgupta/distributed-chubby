package com.hkg.chubby.namespace;

import com.hkg.chubby.common.CellId;
import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.LockGeneration;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class SequencerCodec {
    private SequencerCodec() {
    }

    public static String encode(Sequencer sequencer) {
        String raw = String.join("|",
                sequencer.cellId().value(),
                sequencer.path().value(),
                sequencer.mode().name(),
                Long.toString(sequencer.generation().value()),
                Long.toUnsignedString(sequencer.sessionId().highBits()),
                Long.toUnsignedString(sequencer.sessionId().lowBits()),
                Long.toUnsignedString(sequencer.handleId().highBits()),
                Long.toUnsignedString(sequencer.handleId().lowBits()),
                Long.toString(sequencer.issuedAtMillis()));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static Sequencer decode(String encoded) {
        String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
        String[] parts = raw.split("\\|", -1);
        if (parts.length != 9) {
            throw new IllegalArgumentException("invalid sequencer");
        }
        return new Sequencer(
                new CellId(parts[0]),
                new PathName(parts[1]),
                LockMode.valueOf(parts[2]),
                new LockGeneration(Long.parseLong(parts[3])),
                new SessionId(Long.parseUnsignedLong(parts[4]), Long.parseUnsignedLong(parts[5])),
                new HandleId(Long.parseUnsignedLong(parts[6]), Long.parseUnsignedLong(parts[7])),
                Long.parseLong(parts[8]));
    }
}
