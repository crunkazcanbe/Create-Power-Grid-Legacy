package org.patryk3211.powergrid.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumParticleTypes;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.electricity.ClientWorldNetworks;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.wire.WireConnection;

import java.util.Collection;

/** Server -> client: wire list changes (full list on join, then add / remove / burn). */
public class WirePacket implements IMessage {
    private static final byte FULL = 0, ADD = 1, REMOVE = 2, BURN = 3;
    private byte op;
    private NBTTagCompound nbt;
    private long id;

    public WirePacket() {}

    public static WirePacket add(WireConnection w) { WirePacket p = new WirePacket(); p.op = ADD; p.nbt = w.write(); return p; }
    public static WirePacket remove(long id) { WirePacket p = new WirePacket(); p.op = REMOVE; p.id = id; return p; }
    public static WirePacket burn(long id) { WirePacket p = new WirePacket(); p.op = BURN; p.id = id; return p; }

    public static WirePacket full(Collection<WireConnection> wires) {
        WirePacket p = new WirePacket();
        p.op = FULL;
        p.nbt = new NBTTagCompound();
        NBTTagList l = new NBTTagList();
        for (WireConnection w : wires) l.appendTag(w.write());
        p.nbt.setTag("W", l);
        return p;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(op);
        if (op == FULL || op == ADD) ByteBufUtils.writeTag(buf, nbt);
        else buf.writeLong(id);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        op = buf.readByte();
        if (op == FULL || op == ADD) nbt = ByteBufUtils.readTag(buf);
        else id = buf.readLong();
    }

    public static class Handler implements IMessageHandler<WirePacket, IMessage> {
        @Override
        public IMessage onMessage(WirePacket msg, MessageContext ctx) {
            org.patryk3211.powergrid.PowerGrid.proxy.scheduleClient(msg::apply);
            return null;
        }
    }

    private void apply() {
        var world = org.patryk3211.powergrid.PowerGrid.proxy.clientWorld();
        if (world == null) return;
        var nets = GlobalElectricNetworks.getWorldNetworks(world);
        if (!(nets instanceof ClientWorldNetworks c)) return;
        switch (op) {
            case FULL -> {
                c.clientReset();
                NBTTagList l = nbt.getTagList("W", Constants.NBT.TAG_COMPOUND);
                for (int i = 0; i < l.tagCount(); i++) c.clientAddWire(WireConnection.read(l.getCompoundTagAt(i)));
            }
            case ADD -> c.clientAddWire(WireConnection.read(nbt));
            case REMOVE -> c.clientRemoveWire(id);
            case BURN -> {
                var w = c.wires.get(id);
                if (w != null) {
                    if (w.curve == null) w.updateCurve(world);
                    var origin = w.origin;
                    double span = w.curve.getCurveSpan();
                    int points = Math.max(4, (int) Math.round(span / 0.25));
                    w.curve.runForPoints(points, (x, y, z) -> world.spawnParticle(EnumParticleTypes.FLAME, origin.x + x, origin.y + y, origin.z + z, 0, 0, 0));
                }
                c.clientRemoveWire(id);
            }
            default -> { }
        }
    }
}
