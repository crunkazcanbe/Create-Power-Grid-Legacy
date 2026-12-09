/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.editor.CircuitDesignTableBlockEntity;

/** switch between the design table screens: 0 = table, 1 = editor, 2 = files */
public class ChangeScreenC2SPacket implements IMessage {
    private BlockPos pos;
    private int screenIndex;

    public ChangeScreenC2SPacket() {}

    public ChangeScreenC2SPacket(TileEntity be, int screenIndex) {
        this.pos = be.getPos();
        this.screenIndex = screenIndex;
    }

    @Override public void toBytes(ByteBuf buf) { buf.writeLong(pos.toLong()); buf.writeInt(screenIndex); }
    @Override public void fromBytes(ByteBuf buf) { pos = BlockPos.fromLong(buf.readLong()); screenIndex = buf.readInt(); }

    public static class Handler implements IMessageHandler<ChangeScreenC2SPacket, IMessage> {
        @Override
        public IMessage onMessage(ChangeScreenC2SPacket msg, MessageContext ctx) {
            var player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if(player.getDistanceSq(msg.pos) > 100) return;
                if(!(player.world.getTileEntity(msg.pos) instanceof CircuitDesignTableBlockEntity table)) return;
                if(msg.screenIndex < 0 || msg.screenIndex > 2) return;
                table.sendData();
                player.openGui(PowerGrid.instance, CircuitDesignTableBlockEntity.GUI_MAIN + msg.screenIndex, player.world, msg.pos.getX(), msg.pos.getY(), msg.pos.getZ());
            });
            return null;
        }
    }
}
