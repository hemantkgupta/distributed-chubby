package com.hkg.chubby.common;

public enum ChubbyError {
    NOT_MASTER,
    NO_QUORUM,
    SESSION_EXPIRED,
    NOT_FOUND,
    ALREADY_EXISTS,
    NOT_DIRECTORY,
    NOT_FILE,
    VERSION_CONFLICT,
    LOCK_BUSY,
    WRONG_OWNER,
    STALE_SEQUENCER,
    INVALID_ARGUMENT,
    LIMIT_EXCEEDED
}
