package org.patryk3211.powergrid.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.wire.WireConnection;

/** Server -> client: simulated node values (+ temperatures, switch states) of nearby electric blocks and wire states. */
public class StatePacket implements IMessage {
    private boolean useDoubles;
    private ByteBuf data;
    private int count, wireCount;
    private ByteBuf wireData;

    public StatePacket() {}

    public StatePacket(boolean useDoubles) {
        this.useDoubles = useDoubles;
        this.data = Unpooled.buffer();
        this.wireData = Unpooled.buffer();
    }

    public void add(ElectricBehaviour b) {
        PacketBuffer entry = new PacketBuffer(Unpooled.buffer());
        b.writeToSync(entry, useDoubles);
        data.writeLong(b.getPos().toLong());
        data.writeInt(entry.readableBytes());
        data.writeBytes(entry);
        count++;
    }

    public void addWire(WireConnection w) {
        wireData.writeLong(w.id);
        wireData.writeFloat((float) w.current());
        wireData.writeFloat(w.temperature);
        wireData.writeFloat(w.glow);
        wireCount++;
    }

    public boolean isEmpty() { return count == 0 && wireCount == 0; }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(useDoubles);
        buf.writeInt(count);
        buf.writeBytes(data);
        buf.writeInt(wireCount);
        buf.writeBytes(wireData);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        useDoubles = buf.readBoolean();
        count = buf.readInt();
        data = Unpooled.buffer();
        for (int i = 0; i < count; i++) {
            long pos = buf.readLong();
            int len = buf.readInt();
            data.writeLong(pos);
            data.writeInt(len);
            data.writeBytes(buf, len);
        }
        wireCount = buf.readInt();
        wireData = buf.readBytes(wireCount * 20);
    }

    public static class Handler implements IMessageHandler<StatePacket, IMessage> {
        @Override
        public IMessage onMessage(StatePacket msg, MessageContext ctx) {
            org.patryk3211.powergrid.PowerGrid.proxy.scheduleClient(() -> msg.apply());
            return null;
        }
    }

    void apply() {
        var world = org.patryk3211.powergrid.PowerGrid.proxy.clientWorld();
        if (world == null) return;
        for (int i = 0; i < count; i++) {
            BlockPos pos = BlockPos.fromLong(data.readLong());
            int len = data.readInt();
            ByteBuf slice = data.readBytes(len);
            var b = BlockEntityBehaviour.get(world, pos, ElectricBehaviour.TYPE);
            if (b == null) continue;
            try {
                b.readFromSync(new PacketBuffer(slice), useDoubles);
            } catch (Exception e) {
                PowerGrid.LOGGER.debug("Bad state sync for {}: {}", pos, e.toString());
            }
        }
        var nets = GlobalElectricNetworks.getWorldNetworks(world);
        for (int i = 0; i < wireCount; i++) {
            long id = wireData.readLong();
            float current = wireData.readFloat(), temp = wireData.readFloat(), glow = wireData.readFloat();
            var w = nets.wires.get(id);
            if (w != null) { w.clientCurrent = current; w.temperature = temp; w.glow = glow; }
        }
    }
}
