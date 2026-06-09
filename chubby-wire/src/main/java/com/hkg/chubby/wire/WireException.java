package com.hkg.chubby.wire;

import com.hkg.chubby.common.ChubbyError;
import com.hkg.chubby.common.ChubbyException;

public final class WireException extends ChubbyException {
    public WireException(ChubbyError error, String message) {
        super(error, message);
    }
}
