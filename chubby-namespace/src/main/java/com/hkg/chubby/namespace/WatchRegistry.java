package com.hkg.chubby.namespace;

import com.hkg.chubby.common.HandleId;
import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.common.SessionId;
import com.hkg.chubby.common.WatchKind;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class WatchRegistry {
    private final Set<WatchRegistration> registrations = new LinkedHashSet<>();

    public synchronized void register(SessionId sessionId, HandleId handleId, PathName path, WatchKind kind) {
        registrations.add(new WatchRegistration(sessionId, handleId, path, kind));
    }

    public synchronized List<WatchEvent> fire(PathName path, WatchKind kind, NodeVersion version, String message) {
        List<WatchEvent> events = new ArrayList<>();
        Iterator<WatchRegistration> iterator = registrations.iterator();
        while (iterator.hasNext()) {
            WatchRegistration registration = iterator.next();
            if (registration.path.equals(path) && registration.kind == kind) {
                events.add(new WatchEvent(
                        registration.sessionId,
                        registration.handleId,
                        path,
                        kind,
                        version,
                        message));
                iterator.remove();
            }
        }
        return events;
    }

    public synchronized void removeSession(SessionId sessionId) {
        registrations.removeIf(registration -> registration.sessionId.equals(sessionId));
    }

    public synchronized int size() {
        return registrations.size();
    }

    private record WatchRegistration(SessionId sessionId, HandleId handleId, PathName path, WatchKind kind) {}
}
