package com.hkg.chubby.tools;

import com.hkg.chubby.client.ChubbyClient;
import com.hkg.chubby.common.ChubbyConfig;
import com.hkg.chubby.common.FakeClock;
import com.hkg.chubby.common.PathName;
import com.hkg.chubby.server.CellBootstrap;
import com.hkg.chubby.server.MasterService;
import java.nio.charset.StandardCharsets;

public final class ChubbyCli {
    private ChubbyCli() {
    }

    public static void main(String[] args) {
        MasterService service = CellBootstrap.localCell(ChubbyConfig.localDefault(), new FakeClock(0));
        ChubbyClient client = new ChubbyClient(service);
        client.startSession();
        PathName path = new PathName(args.length > 0 ? args[0] : "/hello");
        client.createFile(path, "world".getBytes(StandardCharsets.UTF_8));
        System.out.println(path + "=" + new String(client.read(path), StandardCharsets.UTF_8));
        System.out.println(service.status());
    }
}
