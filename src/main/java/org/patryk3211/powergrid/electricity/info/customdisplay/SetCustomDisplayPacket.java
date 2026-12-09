/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2 (SetCustomDisplayC2SPacket).
 */
package org.patryk3211.powergrid.electricity.info.customdisplay;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.utility.Unit;

public class SetCustomDisplayPacket implements IMessage {
    public static final int MAX_UNIT_STR_LENGTH = 16;
    private BlockPos pos;
    private String equation;
    private boolean prefixes;
    private int unit = -1;
    private String unitStr = "";

    public SetCustomDisplayPacket() {}

    public SetCustomDisplayPacket(BlockPos pos, String equation, boolean prefixes, Unit unit, String unitStr) {
        this.pos = pos;
        this.equation = equation.length() > 100 ? equation.substring(0, 100) : equation;
        this.prefixes = prefixes;
        this.unit = unit == null ? -1 : unit.ordinal();
        this.unitStr = unitStr == null ? "" : unitStr;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(pos.toLong());
        ByteBufUtils.writeUTF8String(buf, equation);
        buf.writeBoolean(prefixes);
        buf.writeByte(unit);
        ByteBufUtils.writeUTF8String(buf, unitStr);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        pos = BlockPos.fromLong(buf.readLong());
        equation = ByteBufUtils.readUTF8String(buf);
        if(equation.length() > 100) equation = equation.substring(0, 100);
        prefixes = buf.readBoolean();
        unit = buf.readByte();
        unitStr = ByteBufUtils.readUTF8String(buf);
        if(unitStr.length() > MAX_UNIT_STR_LENGTH) unitStr = unitStr.substring(0, MAX_UNIT_STR_LENGTH);
    }

    public static class Handler implements IMessageHandler<SetCustomDisplayPacket, IMessage> {
        @Override
        public IMessage onMessage(SetCustomDisplayPacket msg, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if(player.getDistanceSq(msg.pos) > 64) return;
                var b = BlockEntityBehaviour.get(player.world, msg.pos, CustomDisplayBehaviour.TYPE);
                if(b == null) return;
                Unit u = msg.unit >= 0 && msg.unit < Unit.values().length ? Unit.values()[msg.unit] : null;
                b.set(msg.equation, u, u == null ? msg.unitStr : null, msg.prefixes);
            });
            return null;
        }
    }
}
