package com.hkg.chubby.paxos;

import com.hkg.chubby.common.Ballot;
import com.hkg.chubby.common.Checksum;
import com.hkg.chubby.common.ChubbyError;
import com.hkg.chubby.common.ChubbyException;
import com.hkg.chubby.common.LogIndex;
import com.hkg.chubby.common.PaxosCommand;
import com.hkg.chubby.common.ReplicaId;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

public final class DurablePaxosStore {
    private static final int STATE_MAGIC = 0x43485058; // CHPX
    private static final int LOG_MAGIC = 0x43484C47; // CHLG
    private static final int VERSION = 1;

    private final ReplicaId replicaId;
    private final Path replicaDir;
    private final Path stateFile;
    private final Path logFile;

    public DurablePaxosStore(ReplicaId replicaId, Path baseDir) {
        this.replicaId = replicaId;
        this.replicaDir = baseDir.resolve("replica-" + replicaId.value()).resolve("paxos");
        this.stateFile = replicaDir.resolve("state.bin");
        this.logFile = replicaDir.resolve("log-000000000001.segment");
        try {
            Files.createDirectories(replicaDir);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public synchronized void saveState(Ballot promisedBallot, LogIndex commitIndex) {
        byte[] payload = encodeStatePayload(promisedBallot, commitIndex);
        writeChecksummedFile(stateFile, payload);
    }

    public synchronized StoredState loadState() {
        if (!Files.exists(stateFile)) {
            return new StoredState(new Ballot(0, replicaId), LogIndex.ZERO);
        }
        byte[] payload = readChecksummedFile(stateFile);
        try (DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(payload))) {
            int magic = in.readInt();
            int version = in.readInt();
            int storedReplica = in.readInt();
            long round = in.readLong();
            int ballotReplica = in.readInt();
            long commitIndex = in.readLong();
            if (magic != STATE_MAGIC || version != VERSION || storedReplica != replicaId.value()) {
                throw new ChubbyException(ChubbyError.INVALID_ARGUMENT, "invalid paxos state file");
            }
            return new StoredState(new Ballot(round, new ReplicaId(ballotReplica)), new LogIndex(commitIndex));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public synchronized void append(CommittedEntry entry) {
        byte[] payload = encodeLogPayload(entry);
        int crc = Checksum.crc32(payload);
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(
                logFile,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND,
                StandardOpenOption.WRITE))) {
            out.writeInt(payload.length + Integer.BYTES);
            out.write(payload);
            out.writeInt(crc);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public synchronized List<StoredLogRecord> loadLog() {
        List<StoredLogRecord> records = new ArrayList<>();
        if (!Files.exists(logFile)) {
            return records;
        }
        try (DataInputStream in = new DataInputStream(Files.newInputStream(logFile))) {
            while (true) {
                int recordLength;
                try {
                    recordLength = in.readInt();
                } catch (EOFException eof) {
                    break;
                }
                if (recordLength < Integer.BYTES) {
                    throw new ChubbyException(ChubbyError.INVALID_ARGUMENT, "invalid log record length");
                }
                byte[] payload = in.readNBytes(recordLength - Integer.BYTES);
                int expectedCrc = in.readInt();
                int actualCrc = Checksum.crc32(payload);
                if (expectedCrc != actualCrc) {
                    throw new ChubbyException(ChubbyError.INVALID_ARGUMENT, "corrupt paxos log record");
                }
                records.add(decodeLogPayload(payload));
            }
            return records;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Path stateFile() {
        return stateFile;
    }

    public Path logFile() {
        return logFile;
    }

    private byte[] encodeStatePayload(Ballot promisedBallot, LogIndex commitIndex) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(STATE_MAGIC);
            out.writeInt(VERSION);
            out.writeInt(replicaId.value());
            out.writeLong(promisedBallot.round());
            out.writeInt(promisedBallot.replicaId().value());
            out.writeLong(commitIndex.value());
            out.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private byte[] encodeLogPayload(CommittedEntry entry) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(LOG_MAGIC);
            out.writeInt(VERSION);
            out.writeLong(entry.index().value());
            out.writeLong(entry.ballot().round());
            out.writeInt(entry.ballot().replicaId().value());
            writeCommand(out, entry.command());
            out.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private StoredLogRecord decodeLogPayload(byte[] payload) throws IOException {
        try (DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(payload))) {
            int magic = in.readInt();
            int version = in.readInt();
            long index = in.readLong();
            long round = in.readLong();
            int ballotReplica = in.readInt();
            if (magic != LOG_MAGIC || version != VERSION) {
                throw new ChubbyException(ChubbyError.INVALID_ARGUMENT, "invalid paxos log payload");
            }
            return new StoredLogRecord(new LogIndex(index), new Ballot(round, new ReplicaId(ballotReplica)), readCommand(in));
        }
    }

    private void writeCommand(DataOutputStream out, PaxosCommand command) throws IOException {
        if (command instanceof PaxosCommand.NoOp noOp) {
            out.writeUTF("NOOP");
            out.writeUTF(noOp.reason());
        } else {
            out.writeUTF(command.getClass().getSimpleName());
            out.writeUTF(command.toString());
        }
    }

    private PaxosCommand readCommand(DataInputStream in) throws IOException {
        String type = in.readUTF();
        String value = in.readUTF();
        if ("NOOP".equals(type)) {
            return new PaxosCommand.NoOp(value);
        }
        return new PaxosCommand.NoOp("recovered opaque command " + type + " " + value);
    }

    private void writeChecksummedFile(Path path, byte[] payload) {
        byte[] tmpPayload = payload.clone();
        int crc = Checksum.crc32(tmpPayload);
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(
                tmp,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE))) {
            out.writeInt(tmpPayload.length);
            out.write(tmpPayload);
            out.writeInt(crc);
            out.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            Files.move(tmp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private byte[] readChecksummedFile(Path path) {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(path))) {
            int length = in.readInt();
            byte[] payload = in.readNBytes(length);
            int expectedCrc = in.readInt();
            int actualCrc = Checksum.crc32(payload);
            if (expectedCrc != actualCrc) {
                throw new ChubbyException(ChubbyError.INVALID_ARGUMENT, "corrupt paxos state file");
            }
            return payload;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public record StoredState(Ballot promisedBallot, LogIndex commitIndex) {}
    public record StoredLogRecord(LogIndex index, Ballot ballot, PaxosCommand command) {}
}
