# distributed-chubby

A Java 17 multi-module companion implementation for Burrows' 2006 Chubby paper.

The repo is built for learning, not production. It preserves the paper's load-bearing shape:
a cell with one master, majority-backed command commitment, a file-system-like namespace,
session leases, handles, advisory locks, sequencers for fencing, watch events, and failover
grace.

## Module Map

| Module | Purpose |
|---|---|
| `chubby-common` | Shared identifiers, config, clocks, validation, command records |
| `chubby-wire` | Hand-rolled binary frame codec and representative request messages |
| `chubby-paxos` | In-process majority commit, ballots, master lease, replica availability |
| `chubby-namespace` | Directories, files, handles, watches, lock table, sequencer verification |
| `chubby-session` | Session leases, keepalive renewal, expiry, failover grace |
| `chubby-server` | Master facade that commits namespace/session commands before applying them |
| `chubby-client` | Small client library with session, handle, cache, lock, and sequencer helpers |
| `chubby-tools` | Local CLI demo entrypoint |
| `chubby-testkit` | In-process cell harness and fake protected resource |

## Build

```bash
gradle build --console=plain
```

Requires JDK 17. No JNI, protobuf, external database, or external consensus service is used.

## What Is Implemented

- Chubby-style path namespace with directories, files, versions, metadata limits, and handles.
- Session lease lifecycle: create, keepalive, expire, cleanup, and master-failover grace.
- Majority-backed command commit through an in-process Paxos-shaped cell facade.
- Advisory shared/exclusive locks tied to `(session, handle)` ownership.
- FIFO waiter promotion for exclusive lock contention.
- Sequencer generation and verification for resource-side stale-holder rejection.
- Client cache invalidation hooks and watch event delivery at the in-process API boundary.
- Testkit harness for master loss, minority partitions, and protected-resource fencing tests.

## What Is Still Simulated

- Paxos is represented as deterministic in-process majority commit, not a wire-compatible
  Multi-Paxos implementation with persistent acceptor files.
- The client and server call each other in-process; `chubby-wire` exists and is tested, but
  TCP transport is not yet wired into the runtime path.
- Snapshots and disk segment formats are documented but not yet durable.
- ACLs are placeholders; the correctness focus is coordination, leases, and fencing.

See `docs/code-companion.md`, `docs/failure-modes.md`, `docs/wire-format.md`, and
`docs/persistence-format.md`.
