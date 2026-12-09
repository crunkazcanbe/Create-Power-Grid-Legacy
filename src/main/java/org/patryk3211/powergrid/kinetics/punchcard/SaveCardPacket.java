package org.patryk3211.powergrid.kinetics.punchcard;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Client -> server: the punched holes of the card in the main hand (upstream SaveCardC2SPacket). */
public class SaveCardPacket implements IMessage {
    private byte[] data = new byte[16];

    public SaveCardPacket() {}
    public SaveCardPacket(byte[] data) { this.data = data; }

    @Override public void toBytes(ByteBuf buf) { buf.writeBytes(data, 0, 16); }
    @Override public void fromBytes(ByteBuf buf) { data = new byte[16]; buf.readBytes(data); }

    public static class Handler implements IMessageHandler<SaveCardPacket, IMessage> {
        @Override
        public IMessage onMessage(SaveCardPacket msg, MessageContext ctx) {
            var player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                var stack = player.getHeldItemMainhand();
                if(!(stack.getItem() instanceof PunchCardItem)) return;
                if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
                stack.getTagCompound().setByteArray("Data", msg.data);
                stack.getTagCompound().setString("Author", player.getName());
            });
            return null;
        }
    }
}
