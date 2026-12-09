/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.base;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.wire.WireItem;

import javax.annotation.Nullable;

/** An electric block: has terminals wires can be attached to. */
public interface IElectric {
    /**
     * Get terminal index located at the given position.
     * @param pos Position inside the block.
     * @return Terminal index as defined in the block entity, -1 if there is no terminal at this position.
     */
    default int terminalIndexAt(IBlockState state, Vec3d pos) {
        for(int i = 0; i < terminalCount(); ++i) {
            var terminal = terminal(state, i);
            if(terminal == null)
                continue;
            if(terminal.check(pos))
                return i;
        }
        return -1;
    }

    default ITerminalPlacement terminalAt(IBlockState state, Vec3d pos) {
        for(int i = 0; i < terminalCount(); ++i) {
            var terminal = terminal(state, i);
            if(terminal == null)
                continue;
            if(terminal.check(pos))
                return terminal;
        }
        return null;
    }

    int terminalCount();

    default boolean accepts(ItemStack wireStack) {
        // By default, only light wires can go directly to devices.
        return WireItem.isLightWire(wireStack);
    }

    /**
     * Get the terminal placement of a given terminal
     * @param state Block state
     * @param index Terminal index
     * @return Terminal placement
     */
    ITerminalPlacement terminal(IBlockState state, int index);

    @Nullable
    default ElectricBehaviour getBehaviour(World world, BlockPos pos, IBlockState state) {
        return BlockEntityBehaviour.get(world, pos, ElectricBehaviour.TYPE);
    }

    @Nullable
    static IElectric getAt(IBlockAccess world, BlockPos pos) {
        var be = world.getTileEntity(pos);
        if(be instanceof IElectric electric)
            return electric;
        var state = world.getBlockState(pos);
        if(state.getBlock() instanceof IElectric electric)
            return electric;
        return null;
    }

    static Vec3d getTerminalPos(World world, BlockPos position, int terminalIndex) {
        Vec3d center = new Vec3d(position.getX() + 0.5, position.getY() + 0.5, position.getZ() + 0.5);
        if(!world.isBlockLoaded(position, false))
            return center;
        var electric = getAt(world, position);
        if(electric == null)
            return center;
        var state = world.getBlockState(position).getActualState(world, position);
        var terminal = electric.terminal(state, terminalIndex);
        if(terminal == null)
            return center;
        var origin = terminal.getOrigin();
        return new Vec3d(position.getX() + origin.x, position.getY() + origin.y, position.getZ() + origin.z);
    }
}
