# ADR 0007: Sessions as Lifetime Boundary

## Decision

Tie handles, locks, watches, and client cache validity to a renewable session lease.

## Rationale

Sessions give the service one cleanup boundary when a client crashes, pauses too long, or
closes intentionally. Expiring a session releases its handles and locks and removes its watch
registrations, which prevents abandoned coordination state from outliving the client.
