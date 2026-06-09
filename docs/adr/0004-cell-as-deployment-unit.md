# ADR 0004: Cell as Deployment Unit

## Decision

Use a Chubby cell as the deployment and replication unit: one `CellId`, one odd replica set,
one namespace, and one current master.

## Rationale

Chubby clients depend on a stable coordination endpoint, not on per-application consensus
groups. Keeping the namespace and master election inside a cell makes failure handling,
quorum sizing, and client cache invalidation a cell-local concern.
