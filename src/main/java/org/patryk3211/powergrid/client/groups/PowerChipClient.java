package org.patryk3211.powergrid.client.groups;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** client side of the PowerChip group: TESRs, partial models, model overrides, screens */
@SideOnly(Side.CLIENT)
public final class PowerChipClient {
    private PowerChipClient() {}
    /** before model registration (PGRender.partial, PGClient.MODEL_OVERRIDES / TESR_ONLY, event handlers) */
    public static void preInit() {
    }
    /** FML init (TESR binding, screens: PGGui.registerClient) */
    public static void init() {
    }
}
