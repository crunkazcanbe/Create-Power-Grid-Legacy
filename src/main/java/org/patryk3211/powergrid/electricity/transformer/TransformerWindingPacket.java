/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2 (TransformerWindingC2SPacket).
 */
package org.patryk3211.powergrid.electricity.transformer;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.WireItem;

/** Client -> server: the number of turns chosen in the winding screen; puts the held wire into winding mode. */
public class TransformerWindingPacket implements IMessage {
    private int nTurns;
    private EnumHand hand;

    public TransformerWindingPacket() {}

    public TransformerWindingPacket(int nTurns, EnumHand hand) {
        this.nTurns = nTurns;
        this.hand = hand;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(nTurns);
        buf.writeByte(hand.ordinal());
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        nTurns = buf.readInt();
        hand = EnumHand.values()[buf.readByte() & 1];
    }

    public static class Handler implements IMessageHandler<TransformerWindingPacket, IMessage> {
        @Override
        public IMessage onMessage(TransformerWindingPacket msg, MessageContext ctx) {
            var player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                var stack = player.getHeldItem(msg.hand);
                if(!(stack.getItem() instanceof WireItem) || !stack.hasTagCompound())
                    return;
                int turns = Math.max(1, Math.min(240, msg.nTurns));
                var tag = stack.getTagCompound();
                if(tag.hasKey("Turns")) {
                    // Alter existing tag
                    tag.setInteger("Turns", turns);
                } else {
                    // Create a new tag
                    var endpoint = IWireEndpoint.deserialize(tag.getCompoundTag("Connection"));
                    if(!(endpoint instanceof BlockWireEndpoint blockEndpoint))
                        return;
                    var nbt = new NBTTagCompound();
                    nbt.setInteger("Turns", turns);
                    var pos = blockEndpoint.getPos();
                    nbt.setIntArray("Initiator", new int[]{pos.getX(), pos.getY(), pos.getZ()});
                    nbt.setInteger("Terminal", blockEndpoint.getTerminal());
                    stack.setTagCompound(nbt);
                }
            });
            return null;
        }
    }
}
