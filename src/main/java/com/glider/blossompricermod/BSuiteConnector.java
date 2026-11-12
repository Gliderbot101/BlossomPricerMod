package com.glider.blossompricermod;
import net.fabricmc.loader.api.FabricLoader;


public class BSuiteConnector {
    public static void retrieveServer() {
        if (FabricLoader.getInstance().isModLoaded("blossomsuite")) {
            String servername = com.zod.suitecore.session.ServerSession.serverDisplayName();
            if (!servername.isEmpty()) {
                BPricer.server = servername.substring(0, 1).toUpperCase() + servername.substring(1).toLowerCase();
            }
        }
    }
}