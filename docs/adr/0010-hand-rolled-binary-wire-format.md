# ADR 0010: Hand-Rolled Binary Wire Format

## Decision

Use a small hand-rolled binary frame format for Chubby messages instead of protobuf, gRPC, or
Java serialization.

## Rationale

The repo is a teaching companion, so the wire boundary should be inspectable and dependency
light. Fixed headers, big-endian integers, explicit payloads, and golden-byte tests make the
format easy to reason about before TCP transport is added.
