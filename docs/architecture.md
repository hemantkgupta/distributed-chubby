# Architecture

This repo models Chubby as a small CP coordination service. The implementation is local and
teaching-oriented, but the module boundaries follow the paper's production shape.

## Runtime Shape

```text
ChubbyClient
    |
MasterService
    |-- InMemoryPaxosCell
    |-- SessionTable
    |-- NamespaceTree
    |-- InvalidationCoordinator
```

A cell is the deployment unit. It has one `CellId`, an odd replica set, one replicated
namespace, and one current master. `CellBootstrap.localCell` wires the local runtime.

The master is the only component that serves client-visible state changes. It validates the
session, commits a `PaxosCommand`, then applies the change to namespace or session state. The
current Paxos path is in-process and majority-shaped, with CRC-checked durable promise and log
records. TCP transport remains the main extension point.

## API Boundaries

| Boundary | Module | Responsibility |
|---|---|---|
| Client library | `chubby-client` | Sessions, handles, cached reads, locks, sequencers |
| Master facade | `chubby-server` | Commit-before-apply command path and invalidations |
| Paxos cell | `chubby-paxos` | Master election, ballots, quorum commit index |
| Namespace | `chubby-namespace` | Directories, files, handles, watches, locks |
| Sessions | `chubby-session` | Lease renewal, expiry, failover grace |
| Wire format | `chubby-wire` | Binary frame codec for the future network boundary |

## Coordination Contracts

- Filesystem-like paths are the metadata API: create, open, stat, read, write, delete, watch,
  and lock.
- Sessions are the lifetime boundary for handles, locks, watches, and cache validity.
- Locks are advisory; correctness-critical resources must verify sequencers.
- Clients may cache file data by version, but the master invalidates cached paths before
  writes and deletes become visible.
- Master failover starts a session grace window and flushes client caches.

## Decision Map

- ADR 0004: cell as deployment unit.
- ADR 0005: master backed by a Paxos log.
- ADR 0006: filesystem namespace API.
- ADR 0007: sessions as lifetime boundary.
- ADR 0003: advisory locks plus sequencers.
- ADR 0008: client cache with master invalidation.
- ADR 0009: session grace during failover.
- ADR 0010: hand-rolled binary wire format.
