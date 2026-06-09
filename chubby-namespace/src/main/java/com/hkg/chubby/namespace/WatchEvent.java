package com.hkg.chubby.namespace;

import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import com.hkg.chubby.common.WatchKind;

public record WatchEvent(
        SessionId sessionId,
        HandleId handleId,
        PathName path,
        WatchKind kind,
        NodeVersion version,
        String message) {}
