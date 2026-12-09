/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2 (DisplayBurnoutS2CPacket).
 */
package org.patryk3211.powergrid.electricity.modulardisplay;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;

/** a display module burned out: sparks + pop at its cell */
public class DisplayBurnoutPacket implements IMessage {
    private BlockPos pos;
    private int slotIndex;

    public DisplayBurnoutPacket() {}
    public DisplayBurnoutPacket(BlockPos pos, int slot) { this.pos = pos; this.slotIndex = slot; }

    @Override public void toBytes(ByteBuf buf) { buf.writeLong(pos.toLong()); buf.writeByte(slotIndex); }
    @Override public void fromBytes(ByteBuf buf) { pos = BlockPos.fromLong(buf.readLong()); slotIndex = buf.readByte(); }

    public static class Handler implements IMessageHandler<DisplayBurnoutPacket, IMessage> {
        @Override
        public IMessage onMessage(DisplayBurnoutPacket msg, MessageContext ctx) {
            PowerGrid.proxy.scheduleClient(() -> {
                var world = PowerGrid.proxy.clientWorld();
                if(world == null) return;
                var state = world.getBlockState(msg.pos);
                if(!(state.getBlock() instanceof ModularDisplayBlock)) return;
                EnumFacing facing = state.getValue(ModularDisplayBlock.HORIZONTAL_FACING);
                float cellX = (msg.slotIndex % 2 * 8 + 4) / 16f;
                float cellY = ((1 - msg.slotIndex / 2) * 8 + 4) / 16f;
                float x, z, y = msg.pos.getY() + cellY;
                switch(facing) {
                    case NORTH -> { x = msg.pos.getX() + cellX; z = msg.pos.getZ(); }
                    case SOUTH -> { x = msg.pos.getX() + (1 - cellX); z = msg.pos.getZ() + 1; }
                    case WEST -> { x = msg.pos.getX(); z = msg.pos.getZ() + (1 - cellX); }
                    case EAST -> { x = msg.pos.getX() + 1; z = msg.pos.getZ() + cellX; }
                    default -> { x = msg.pos.getX() + .5f; z = msg.pos.getZ() + .5f; }
                }
                // 1.12: vanilla sparks (upstream SparkParticleData.explodeParticles is in the particles package)
                for(int i = 0; i < 10; i++)
                    world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, x, y, z,
                            facing.getXOffset() * 0.1 + (world.rand.nextDouble() - .5) * .15, world.rand.nextDouble() * .1,
                            facing.getZOffset() * 0.1 + (world.rand.nextDouble() - .5) * .15);
                ModdedSoundEvents.COMPONENT_EXPLODE.playClient(world, msg.pos, 1.0f, world.rand.nextFloat() * 0.1f + 0.9f);
            });
            return null;
        }
    }
}
