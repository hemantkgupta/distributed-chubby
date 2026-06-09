# Persistence Format

This repository persists Paxos acceptor state and committed command-log records for tests.
Namespace snapshots and session checkpoints are still the next persistence layer.

- `data/replica-N/paxos/state.bin` for promised ballot and commit index.
- `data/replica-N/paxos/log-*.segment` for length-prefixed, CRC-checked command records.
- `data/replica-N/snapshots/namespace-<index>.snap` for namespace, handles, sessions, locks,
  and last included log index. Not implemented yet.
- `data/replica-N/sessions.checkpoint` as recovery assistance only. Not implemented yet.

The code already carries `LogIndex`, `Ballot`, `PaxosCommand`, namespace values, and session
records as stable Java values.
