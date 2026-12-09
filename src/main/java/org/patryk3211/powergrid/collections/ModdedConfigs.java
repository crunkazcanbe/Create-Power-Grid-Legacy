package org.patryk3211.powergrid.collections;

import net.minecraftforge.common.config.Configuration;
import org.patryk3211.powergrid.config.*;

import java.io.File;

/** Power Grid's configs on one Forge 1.12 Configuration file (config/powergrid.cfg): server, common and client sections. */
public class ModdedConfigs {
    private static CServer server = new CServer();
    private static CCommon common = new CCommon();
    private static CClient client = new CClient();
    private static Configuration file;

    public static CServer server() { return server; }
    public static CCommon common() { return common; }
    public static CClient client() { return client; }

    public static void register(File configDir) {
        file = new Configuration(new File(configDir, "powergrid.cfg"));
        reload();
    }

    public static void reload() {
        if (file == null) return;
        file.load();
        server.registerAll(file, null);
        common.registerAll(file, null);
        client.registerAll(file, "client");
        BlockValues.load(file);
        if (file.hasChanged()) file.save();
        server.onLoad(); common.onLoad(); client.onLoad();
    }

    public static void save() { if (file != null) file.save(); }

    public static boolean logsEnabled() {
        return common.lotsOfLogs.get();
    }
}
