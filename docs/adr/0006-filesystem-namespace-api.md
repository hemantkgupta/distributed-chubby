# ADR 0006: Filesystem Namespace API

## Decision

Expose coordination state through a filesystem-like namespace of directories, small files,
handles, versions, watches, and per-path locks.

## Rationale

The filesystem shape gives clients a familiar metadata API for leader pointers, service
discovery records, configuration, and coarse locks. It also keeps Chubby out of the high-QPS
data path: files are small metadata objects, not an application storage engine.
