package org.patryk3211.powergrid.client;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** client registration of the device groups (TESRs, model overrides) */
@SideOnly(Side.CLIENT)
public final class ClientGroups {
    private ClientGroups() {}
    public static void preInit() {
        org.patryk3211.powergrid.client.groups.MetersClient.preInit();
        org.patryk3211.powergrid.client.groups.LightsClient.preInit();
        org.patryk3211.powergrid.client.groups.SwitchingClient.preInit();
        org.patryk3211.powergrid.client.groups.KineticsClient.preInit();
        org.patryk3211.powergrid.client.groups.StorageClient.preInit();
        org.patryk3211.powergrid.client.groups.CircuitsClient.preInit();
        org.patryk3211.powergrid.client.groups.PowerChipClient.preInit();
    }

    public static void init() {
        org.patryk3211.powergrid.client.groups.MetersClient.init();
        org.patryk3211.powergrid.client.groups.LightsClient.init();
        org.patryk3211.powergrid.client.groups.SwitchingClient.init();
        org.patryk3211.powergrid.client.groups.KineticsClient.init();
        org.patryk3211.powergrid.client.groups.StorageClient.init();
        org.patryk3211.powergrid.client.groups.CircuitsClient.init();
        org.patryk3211.powergrid.client.groups.PowerChipClient.init();
    }
}
