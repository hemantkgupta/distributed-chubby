# ADR 0002: Shared Service Over Embedded Paxos

## Decision

Model Chubby as a shared coordination service rather than a Paxos library embedded in each
application.

## Rationale

This is the product decision in the paper. Application teams need leader election, metadata
pointers, and coarse locks without owning consensus implementation details.
