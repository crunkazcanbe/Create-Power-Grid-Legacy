package org.patryk3211.powergrid.network;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import org.patryk3211.powergrid.PowerGrid;

/** Power Grid's packet channel. */
public final class PGNet {
    private PGNet() {}
    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(PowerGrid.MOD_ID);

    private static final java.util.List<Object[]> EXTRA = new java.util.ArrayList<>();

    /** groups add their packets here during PGRegistry.init (before register() runs) */
    public static <REQ extends IMessage> void add(Class<? extends net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler<REQ, ? extends IMessage>> handler, Class<REQ> msg, Side side) {
        EXTRA.add(new Object[]{handler, msg, side});
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(StatePacket.Handler.class, StatePacket.class, id++, Side.CLIENT);
        CHANNEL.registerMessage(WirePacket.Handler.class, WirePacket.class, id++, Side.CLIENT);
        CHANNEL.registerMessage(WireCutPacket.Handler.class, WireCutPacket.class, id++, Side.SERVER);
        CHANNEL.registerMessage(ValuePacket.Handler.class, ValuePacket.class, id++, Side.SERVER);
        for (Object[] e : EXTRA)
            CHANNEL.registerMessage((Class) e[0], (Class) e[1], id++, (Side) e[2]);
    }

    public static void sendToDimension(IMessage msg, int dim) { CHANNEL.sendToDimension(msg, dim); }
    public static void sendTo(IMessage msg, EntityPlayerMP player) { CHANNEL.sendTo(msg, player); }
}
