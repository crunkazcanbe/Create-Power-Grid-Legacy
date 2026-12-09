/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.special.SplitTransformerControllerWire;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.patryk3211.powergrid.electricity.sim.special.SplitTransformerControllerWire.AVG_SAMPLE_COUNT;

/** Each side of the portal holds one controller wire; the pair (same link id) exchanges power across the dimensions. */
public class NetherTransformerBlockEntity extends ElectricBlockEntity {
    private static final Map<UUID, TransformerEntry> TRANSFORMERS = new HashMap<>();

    private UUID id;
    private boolean secondary;

    private SplitTransformerControllerWire wire;

    @Override
    public void initialize() {
        super.initialize();
        if(world.isRemote)
            return;
        // Verify the portal exists.
        var state = world.getBlockState(pos);
        if(!(state.getBlock() instanceof NetherTransformerBlock))
            return;
        var axis = state.getValue(NetherTransformerBlock.HORIZONTAL_AXIS);
        var portal = pos.offset(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis), NetherTransformerBlock.portalOffset(state));
        if(world.getBlockState(portal).getBlock() != Blocks.PORTAL) {
            // Destroy this transformer without drops (other side was *likely* already destroyed)
            world.setBlockState(pos.down(), Blocks.AIR.getDefaultState(), 2);
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
        }
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        wire = new SplitTransformerControllerWire(builder.terminalNode(0), builder.terminalNode(1), 0.0075, 75);
        builder.add(wire);
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        if(id == null || clientPacket)
            return;
        tag.setUniqueId("Link", id);
        tag.setBoolean("Secondary", secondary);
        var avgData = new NBTTagList();
        for(int i = 0; i < AVG_SAMPLE_COUNT; ++i)
            avgData.appendTag(new NBTTagDouble(wire.samples[i]));
        tag.setTag("TrAvgDat", avgData);
        tag.setInteger("AvgHead", wire.avgHead);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        if(!tag.hasUniqueId("Link") || clientPacket)
            return;
        id = tag.getUniqueId("Link");
        secondary = tag.getBoolean("Secondary");
        if(id != null)
            TRANSFORMERS.computeIfAbsent(id, $ -> new TransformerEntry()).setWire(secondary, wire);
        var avgData = tag.getTagList("TrAvgDat", Constants.NBT.TAG_DOUBLE);
        if(avgData.tagCount() == AVG_SAMPLE_COUNT) {
            for(int i = 0; i < AVG_SAMPLE_COUNT; ++i)
                wire.samples[i] = avgData.getDoubleAt(i);
            wire.avgHead = tag.getInteger("AvgHead");
        }
    }

    private void unlink() {
        if(id == null)
            return;
        var entry = TRANSFORMERS.get(id);
        if(entry == null)
            return;
        entry.setWire(secondary, null);
        if(entry.isEmpty())
            TRANSFORMERS.remove(id);
    }

    @Override
    public void remove() {
        super.remove();
        unlink();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        unlink();
    }

    /** remove the twin on the other side of the portal (called when this one is broken) */
    public void destroyOtherSide() {
        if(!(world instanceof WorldServer level))
            return;
        var state = world.getBlockState(pos);
        if(!(state.getBlock() instanceof NetherTransformerBlock))
            return;
        var axis = state.getValue(NetherTransformerBlock.HORIZONTAL_AXIS);
        var dir = EnumFacing.getFacingFromAxis(NetherTransformerBlock.portalOffset(state) > 0 ? EnumFacing.AxisDirection.POSITIVE : EnumFacing.AxisDirection.NEGATIVE, axis);
        var side = TransformerCoreBlock.otherSide(level, pos.down(), dir);
        if(side == null)
            return;
        var otherLevel = (WorldServer) side[0];
        var otherPos = (net.minecraft.util.math.BlockPos) side[1];
        for(var p : new net.minecraft.util.math.BlockPos[]{otherPos, otherPos.offset(((EnumFacing) side[2]).getOpposite(), 2)}) {
            if(otherLevel.getBlockState(p).getBlock() instanceof NetherTransformerBlock && otherLevel.getBlockState(p.up()).getBlock() instanceof NetherTransformerBlock) {
                otherLevel.setBlockState(p.up(), Blocks.AIR.getDefaultState(), 2);
                otherLevel.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                return;
            }
        }
    }

    public void link(UUID id, boolean secondary) {
        this.id = id;
        this.secondary = secondary;
        behaviours();
        TRANSFORMERS.computeIfAbsent(id, $ -> new TransformerEntry()).setWire(secondary, wire);
        markDirty();
    }

    private static class TransformerEntry {
        public SplitTransformerControllerWire wire1;
        public SplitTransformerControllerWire wire2;

        public void setWire1(@Nullable SplitTransformerControllerWire wire) {
            if(wire1 != null) {
                wire1.secondary = null;
                if(wire2 != null)
                    wire2.secondary = null;
            }
            wire1 = wire;
            if(wire1 == null)
                return;
            if(wire1.secondary != null)
                wire1.secondary.secondary = null;
            wire1.secondary = wire2;
            if(wire2 != null)
                wire2.secondary = wire1;
        }

        public void setWire2(@Nullable SplitTransformerControllerWire wire) {
            if(wire2 != null) {
                wire2.secondary = null;
                if(wire1 != null)
                    wire1.secondary = null;
            }
            wire2 = wire;
            if(wire2 == null)
                return;
            if(wire2.secondary != null)
                wire2.secondary.secondary = null;
            wire2.secondary = wire1;
            if(wire1 != null)
                wire1.secondary = wire2;
        }

        public void setWire(boolean secondary, @Nullable SplitTransformerControllerWire wire) {
            if(secondary) setWire2(wire); else setWire1(wire);
        }

        public boolean isEmpty() {
            return wire1 == null && wire2 == null;
        }
    }
}
