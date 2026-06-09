# Failure Modes

| Failure | Current behavior | Production extension |
|---|---|---|
| Master unavailable | `InMemoryPaxosCell` elects a new available replica, persists ballot/log state, and starts failover grace. | Move prepare/accept/commit traffic to TCP. |
| Minority partition | Commands fail when fewer than quorum replicas are available. | Preserve the same fail-closed behavior over TCP. |
| Client crash | Session expiry releases handles and locks. | Persist renewal checkpoints for failover recovery. |
| Client pause past lease | Sequencer verification rejects stale generations after regrant. | Require resource-side fencing adapters before critical namespace onboarding. |
| Lost cache invalidation | Missed ACK disables that session's cache; failover flushes all registered client caches. | Persist suspicious-session state if TCP transport is added. |
| Old master returns | In-process cell demotes old master by availability/election state and durable ballot monotonicity. | Reject lower ballots across real replica RPCs. |
