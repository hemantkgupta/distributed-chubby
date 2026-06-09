# Chubby Code Companion

This companion maps the Chubby paper arc to concrete code in this repo.

## Paper Contract

Chubby is a small CP coordination service. It is not a high-QPS data store and it is not a
local mutex library. The implementation keeps the paper's contracts explicit:

- A `Cell` owns one namespace and elects one master.
- Namespace mutations are committed before becoming visible.
- Sessions are the lifetime boundary for handles, locks, callbacks, and cached data.
- Locks are advisory unless a protected resource verifies sequencers.
- Master failover pauses service and protects healthy sessions with a grace window.

## Implemented Boundaries

| Paper idea | Code |
|---|---|
| Cell and master | `chubby-paxos/InMemoryPaxosCell`, `chubby-server/CellBootstrap` |
| Durable promise/log records | `chubby-paxos/DurablePaxosStore` |
| Filesystem namespace | `chubby-namespace/NamespaceTree` |
| Sessions and leases | `chubby-session/SessionTable` |
| Handles and callbacks | `chubby-namespace/OpenHandle`, `WatchRegistry` |
| Advisory locks | `chubby-namespace/LockTable` |
| Sequencers | `chubby-namespace/SequencerCodec` |
| Cache invalidation | `chubby-server/InvalidationCoordinator` |
| Client library | `chubby-client/ChubbyClient` |
| Protected resource check | `chubby-testkit/FakeProtectedResource` |

## Remaining Gaps

The durable store persists promises, commit index, and command-log records, but the consensus
protocol is still an in-process majority simulation. The next deepening step is to connect
real prepare/accept/commit messages over the `chubby-wire` frame codec and add follower
catch-up from snapshots.
