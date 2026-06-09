package com.hkg.chubby.common;

import java.util.zip.CRC32;

public final class Checksum {
    private Checksum() {
    }

    public static int crc32(byte[] bytes) {
        CRC32 crc32 = new CRC32();
        crc32.update(bytes);
        return (int) crc32.getValue();
    }
}
