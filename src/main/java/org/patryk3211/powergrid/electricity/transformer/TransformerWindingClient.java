package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.util.EnumHand;

/** opens the winding screen; only ever called on the client (the screen class is client-only) */
public final class TransformerWindingClient {
    private TransformerWindingClient() {}

    public static void open(TransformerBlock block, EnumHand hand, int current, int primaryTurns) {
        org.patryk3211.powergrid.client.groups.SwitchingClient.openWinding(block.getMaxTurns(), hand, current, primaryTurns);
    }
}
