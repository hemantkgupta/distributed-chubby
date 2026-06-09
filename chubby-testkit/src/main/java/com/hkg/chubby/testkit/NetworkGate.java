package com.hkg.chubby.testkit;

import com.hkg.chubby.common.ReplicaId;
import java.util.HashSet;
import java.util.Set;

public final class NetworkGate {
    private final Set<Link> droppedLinks = new HashSet<>();

    public synchronized void drop(ReplicaId a, ReplicaId b) {
        droppedLinks.add(new Link(a, b));
        droppedLinks.add(new Link(b, a));
    }

    public synchronized void heal(ReplicaId a, ReplicaId b) {
        droppedLinks.remove(new Link(a, b));
        droppedLinks.remove(new Link(b, a));
    }

    public synchronized void partition(Iterable<ReplicaId> left, Iterable<ReplicaId> right) {
        for (ReplicaId a : left) {
            for (ReplicaId b : right) {
                drop(a, b);
            }
        }
    }

    public synchronized boolean allows(ReplicaId from, ReplicaId to) {
        return !droppedLinks.contains(new Link(from, to));
    }

    public synchronized int droppedLinkCount() {
        return droppedLinks.size();
    }

    private record Link(ReplicaId from, ReplicaId to) {}
}
