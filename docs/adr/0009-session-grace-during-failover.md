# ADR 0009: Session Grace During Failover

## Decision

Start a failover grace window when the current master is lost so known sessions can renew
before normal expiry cleanup resumes.

## Rationale

Master failover should pause service without converting every transient master loss into
client-visible lock loss. Grace preserves healthy sessions during election churn while still
allowing stale sessions to expire after the window closes.
