# ADR 0005: Master Backed by Paxos Log

## Decision

Back every master-visible mutation with a `PaxosCommand` committed through the cell before
applying it to namespace or session state.

## Rationale

The master is a lease holder, not the source of truth by itself. A majority-backed log gives
the implementation one ordered stream for session, namespace, handle, lock, and watch changes.
The current code keeps this in-process while preserving the commit-before-apply boundary.
