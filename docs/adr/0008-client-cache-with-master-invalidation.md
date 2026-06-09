# ADR 0008: Client Cache With Master Invalidation

## Decision

Allow clients to cache file reads by path and version, with the master invalidating cached
paths before writes, deletes, or failover-sensitive state changes proceed.

## Rationale

Read caching keeps common metadata reads cheap while preserving the master's authority over
freshness. A client that misses an invalidation has its cache disabled until it can safely
rejoin the invalidation stream.
