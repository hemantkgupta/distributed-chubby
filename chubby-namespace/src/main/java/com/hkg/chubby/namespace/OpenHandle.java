package com.hkg.chubby.namespace;

import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;

public record OpenHandle(SessionId sessionId, HandleId handleId, PathName path, int eventMask, long openedAtMillis) {}
