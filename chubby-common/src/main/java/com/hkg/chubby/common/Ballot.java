package com.hkg.chubby.common;

public record Ballot(long round, ReplicaId replicaId) implements Comparable<Ballot> {
    public Ballot {
        if (round < 0) {
            throw new IllegalArgumentException("ballot round must be non-negative");
        }
    }

    public Ballot nextFor(ReplicaId candidate) {
        return new Ballot(round + 1, candidate);
    }

    @Override
    public int compareTo(Ballot other) {
        int byRound = Long.compare(round, other.round);
        return byRound != 0 ? byRound : replicaId.compareTo(other.replicaId);
    }
}
