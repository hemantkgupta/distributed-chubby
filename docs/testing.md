# Testing

Run all tests:

```bash
./gradlew build --console=plain
```

Current coverage: 34 JUnit tests across 9 test classes.

| Area | Test class | Main checks |
|---|---|---|
| Common values | `CommonTypesTest` | path validation, config quorum, fake clock |
| Wire format | `FrameCodecTest` | frame round trip, acquire-lock payload, bad length, unknown type |
| Paxos cell | `InMemoryPaxosCellTest` | quorum commit, master failover, no-quorum failure, lease renewal |
| Durability | `DurablePaxosStoreTest` | promise/log restart recovery, CRC corruption rejection |
| Namespace | `NamespaceTreeTest` | create/open/write/read, lock promotion, stale sequencer, locked delete, expiry cleanup |
| Sessions | `SessionTableTest` | keepalive, timeout expiry, failover grace |
| Server facade | `MasterServiceTest` | commit-before-visibility path, failover grace, sequencer fencing, invalidation ACK, expiry reap |
| Client | `ChubbyClientTest` | cached reads, write invalidation, sequenced lock |
| Harness | `ChubbyCellHarnessTest` | master kill, minority/majority partition, protected resource, network gate |

The remaining large gaps from the paper-faithful plan are TCP replica/client transport,
snapshot install and compaction, long-poll event delivery over the wire, and a full 120+ unit /
32+ integration test matrix. The current repo focuses on a coherent executable correctness
core rather than a partial network server.
