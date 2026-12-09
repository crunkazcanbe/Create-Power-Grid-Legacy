/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.inductionrotor;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.kinetics.generator.rotor.AbstractRotorBlock;

/** generator_induction_rotor / generator_large_induction_rotor (the large one reads windings 2 blocks out, 4x field). */
public class InductionRotorBlock extends AbstractRotorBlock {
    public final boolean large;

    public InductionRotorBlock(boolean large) {
        this.large = large;
        tileFactory = large ? LargeInductionRotorBlockEntity::new : InductionRotorBlockEntity::new;
    }

    @Override
    public float getInertia() {
        var g = ModdedConfigs.server().kinetics.generatorControls;
        return large ? g.generatorLargeInductionRotorInertia.getF() : g.generatorInductionRotorInertia.getF();
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        super.neighborChanged(state, world, pos, blockIn, fromPos);
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof InductionRotorBlockEntity r && !large)
            r.neighborsChanged();
    }
}
