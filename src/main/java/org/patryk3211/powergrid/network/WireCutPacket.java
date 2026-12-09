package org.patryk3211.powergrid.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.wire.WireItem;

/** Client -> server: the player broke (punched / cut) a hanging wire. */
public class WireCutPacket implements IMessage {
    private long id;

    public WireCutPacket() {}
    public WireCutPacket(long id) { this.id = id; }

    @Override public void toBytes(ByteBuf buf) { buf.writeLong(id); }
    @Override public void fromBytes(ByteBuf buf) { id = buf.readLong(); }

    public static class Handler implements IMessageHandler<WireCutPacket, IMessage> {
        @Override
        public IMessage onMessage(WireCutPacket msg, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                var nets = GlobalElectricNetworks.getWorldNetworks(player.world);
                var w = nets.wires.get(msg.id);
                if (w == null) return;
                Vec3d a = w.endpoint1.getExactPosition(player.world), b = w.endpoint2.getExactPosition(player.world);
                Vec3d eye = player.getPositionEyes(1);
                double reach = 8;
                if (eye.distanceTo(a) > reach + a.distanceTo(b) && eye.distanceTo(b) > reach + a.distanceTo(b)) return;
                WireItem.onWireCut(player, nets, w);
            });
            return null;
        }
    }
}
