# Glossary

- **Cell**: Chubby deployment unit with one replicated namespace and one current master.
- **Master**: Replica currently allowed to serve client-visible mutations.
- **Session**: Renewable lease that owns handles, locks, watches, and cache validity.
- **Handle**: Open reference to a namespace path, carrying requested event interests.
- **Sequencer**: Fencing token derived from lock generation and ownership identity.
- **Lock delay**: Delay before a released conflicting lock can be re-acquired.
- **Failover grace**: Window after master election where known sessions can renew before expiry.
