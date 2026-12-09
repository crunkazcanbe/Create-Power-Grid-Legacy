/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2 (EnergyMeterInteractionC2SPacket).
 */
package org.patryk3211.powergrid.electricity.gauge;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class EnergyMeterInteractionPacket implements IMessage {
    public enum Action { PRECISION_WH, PRECISION_KWH, ZERO }

    private Action action;
    private BlockPos pos;

    public EnergyMeterInteractionPacket() {}

    public EnergyMeterInteractionPacket(Action action, BlockPos pos) {
        this.action = action;
        this.pos = pos;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(action.ordinal());
        buf.writeLong(pos.toLong());
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int a = buf.readByte();
        action = a >= 0 && a < Action.values().length ? Action.values()[a] : Action.PRECISION_KWH;
        pos = BlockPos.fromLong(buf.readLong());
    }

    public static class Handler implements IMessageHandler<EnergyMeterInteractionPacket, IMessage> {
        @Override
        public IMessage onMessage(EnergyMeterInteractionPacket msg, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if(player.getDistanceSq(msg.pos) > 64) return;
                if(!(player.world.getTileEntity(msg.pos) instanceof EnergyMeterBlockEntity meter)) return;
                switch(msg.action) {
                    case ZERO -> meter.zero();
                    case PRECISION_WH -> meter.setPrecise(true);
                    case PRECISION_KWH -> meter.setPrecise(false);
                }
            });
            return null;
        }
    }
}
