# ADR 0003: Advisory Locks Plus Sequencers

## Decision

Locks are advisory namespace state. Correctness-critical protected resources must verify a
sequencer before accepting writes.

## Rationale

A lock service can order ownership, but it cannot stop an old paused holder from writing to
an external resource unless that resource participates in fencing.
