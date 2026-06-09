package com.hkg.chubby.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.FakeClock;
import com.hkg.chubby.common.LockMode;
import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.namespace.OpenHandle;
import com.hkg.chubby.server.CellBootstrap;
import com.hkg.chubby.server.MasterService;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ChubbyClientTest {
    @Test
    void clientCachesReadsAndInvalidatesOnWrite() {
        MasterService service = CellBootstrap.localCell(ChubbyConfig.localDefault(), new FakeClock(0));
        ChubbyClient client = new ChubbyClient(service);
        client.startSession();
        PathName path = new PathName("/cfg");
        client.createFile(path, "a".getBytes(StandardCharsets.UTF_8));
        OpenHandle handle = client.open(path, 0);

        assertThat(new String(client.read(path), StandardCharsets.UTF_8)).isEqualTo("a");
        assertThat(client.cacheSize()).isEqualTo(1);
        client.write(handle, path, "b".getBytes(StandardCharsets.UTF_8), NodeVersion.ZERO);

        assertThat(client.cacheSize()).isZero();
        assertThat(new String(client.read(path), StandardCharsets.UTF_8)).isEqualTo("b");
    }

    @Test
    void clientCanAcquireSequencedLock() {
        MasterService service = CellBootstrap.localCell(ChubbyConfig.localDefault(), new FakeClock(0));
        ChubbyClient client = new ChubbyClient(service);
        client.startSession();
        PathName path = new PathName("/lock");
        client.createFile(path, new byte[0]);
        OpenHandle handle = client.open(path, 0);

        assertThat(client.acquire(handle, path, LockMode.EXCLUSIVE, false).acquired()).isTrue();
        assertThat(client.sequencer(handle, path)).isNotBlank();
    }
}
