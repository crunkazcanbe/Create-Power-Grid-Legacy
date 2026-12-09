/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.IEndpointAliases;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public class TransformerMediumBlockEntity extends TransformerBlockEntity implements IEndpointAliases {
    private int coils;

    private IBlockState state() {
        return world.getBlockState(pos);
    }

    public boolean isMain() {
        var s = getBlockState();
        return s == null || !(s.getBlock() instanceof TransformerMediumBlock) || s.getValue(TransformerMediumBlock.PART) == 0;
    }

    @Override
    public boolean isHolder() {
        return isMain();
    }

    @Nullable
    public TransformerMediumBlockEntity getMain() {
        if(isMain())
            return this;
        var s = state();
        if(!(s.getBlock() instanceof TransformerMediumBlock))
            return null;
        return world.getTileEntity(TransformerMediumBlock.mainPos(pos, s)) instanceof TransformerMediumBlockEntity m ? m : null;
    }

    public int coilCount() {
        return coils;
    }

    private EnumFacing cachedPlus = EnumFacing.EAST;

    /** +axis direction of the 2x2 (cached: still needed while the blocks are being removed) */
    private EnumFacing plus() {
        var s = state();
        if(s.getBlock() instanceof TransformerMediumBlock)
            cachedPlus = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, s.getValue(TransformerMediumBlock.HORIZONTAL_AXIS));
        return cachedPlus;
    }

    @Override
    public Collection<BlockWireEndpoint> aliasEndpoints(int terminal) {
        if(!isMain())
            return Collections.emptyList();
        return Collections.singletonList(terminal < 2 ? new BlockWireEndpoint(pos.up(), terminal) : new BlockWireEndpoint(pos.offset(plus()).up(), terminal));
    }

    @Override
    public double coreAl() {
        return ModdedConfigs.server().electricity.mediumCoreAl.get();
    }

    @Override
    public double couplingFactor() {
        return ModdedConfigs.server().electricity.mediumCoreK.get();
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        var b = super.specifyThermalBehaviour();
        if(b != null) {
            if(isMain()) {
                b.overheatCallback(() -> {
                    // Destroy all 4 blocks of the transformer
                    var p = plus();
                    world.destroyBlock(pos, false);
                    world.destroyBlock(pos.offset(p), false);
                    world.destroyBlock(pos.up(), false);
                    world.destroyBlock(pos.offset(p).up(), false);
                });
            } else {
                b.behaviourFlags(ThermalBehaviour.OVERHEAT_PARTICLES);
            }
        }
        return b;
    }

    @Override
    public void updateCoilBlockState() {
        coils = secondaryCoil.isDefined() ? 2 : primaryCoil.isDefined() ? 1 : 0;
        var p = plus();
        for(var q : new BlockPos[]{pos, pos.offset(p), pos.up(), pos.offset(p).up()})
            world.markBlockRangeForRenderUpdate(q, q);
    }

    @Override
    protected void read(net.minecraft.nbt.NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        int old = coils;
        coils = secondaryCoil.isDefined() ? 2 : primaryCoil.isDefined() ? 1 : 0;
        if(clientPacket && old != coils && world != null) {
            var p = plus();
            world.markBlockRangeForRenderUpdate(pos.add(-1, 0, -1), pos.offset(p).up().add(1, 0, 1));
        }
    }

    @Override
    public void tick() {
        if(isMain()) {
            super.tick();
        } else {
            behaviours();
            if(thermalBehaviour != null) {
                var main = getMain();
                if(main != null)
                    thermalBehaviour.track(main.thermalBehaviour);
                thermalBehaviour.tick();
            }
        }
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        if(isMain()) {
            super.addBehaviours(behaviours);
        } else {
            thermalBehaviour = specifyThermalBehaviour();
            if(thermalBehaviour != null)
                behaviours.add(thermalBehaviour);
        }
    }

    @Nullable
    @Override
    public ITerminalPlacement connectedTerminal(IBlockState state, int index) {
        if(isMain())
            return super.connectedTerminal(state, index);
        var m = getMain();
        return m == null ? null : m.connectedTerminal(state, index);
    }

    @Override
    protected int connectedTerminalIndex(int index) {
        if(isMain())
            return super.connectedTerminalIndex(index);
        var m = getMain();
        return m == null ? -1 : m.connectedTerminalIndex(index);
    }

    @Nonnull
    @Override
    public BlockPos connectedTerminalPosition(BlockPos pos, IBlockState state, int index) {
        int part = state.getValue(TransformerMediumBlock.PART);
        var plus = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, state.getValue(TransformerMediumBlock.HORIZONTAL_AXIS));
        int offset = switch(connectedTerminalIndex(index)) {
            case 0, 1 -> part == 2 ? 0 : -1;
            case 2, 3 -> part == 3 ? 0 : 1;
            default -> 0;
        };
        return pos.offset(plus, offset);
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        if(isMain())
            return super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        var m = getMain();
        return m != null && m.addToGoggleTooltip(tooltip, isPlayerSneaking);
    }
}
