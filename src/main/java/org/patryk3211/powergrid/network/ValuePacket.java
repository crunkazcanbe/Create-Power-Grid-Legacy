package org.patryk3211.powergrid.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;

/** Client -> server: set a value-box (Create scroll value) setting of a block. */
public class ValuePacket implements IMessage {
    private BlockPos pos;
    private int slot, value;

    public ValuePacket() {}
    public ValuePacket(BlockPos pos, int slot, int value) { this.pos = pos; this.slot = slot; this.value = value; }

    @Override public void toBytes(ByteBuf buf) { buf.writeLong(pos.toLong()); buf.writeInt(slot); buf.writeInt(value); }
    @Override public void fromBytes(ByteBuf buf) { pos = BlockPos.fromLong(buf.readLong()); slot = buf.readInt(); value = buf.readInt(); }

    public static class Handler implements IMessageHandler<ValuePacket, IMessage> {
        @Override
        public IMessage onMessage(ValuePacket msg, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (player.getDistanceSq(msg.pos) > 64) return;
                var te = player.world.getTileEntity(msg.pos);
                var list = ScrollValueBehaviour.all(te);
                if (msg.slot < 0 || msg.slot >= list.size()) return;
                list.get(msg.slot).setValue(msg.value);
            });
            return null;
        }
    }
}
