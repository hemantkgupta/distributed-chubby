package com.hkg.chubby.paxos;

import com.hkg.chubby.common.Ballot;
import com.hkg.chubby.common.LogIndex;
import com.hkg.chubby.common.PaxosCommand;

public record CommittedEntry(LogIndex index, Ballot ballot, PaxosCommand command) {}
