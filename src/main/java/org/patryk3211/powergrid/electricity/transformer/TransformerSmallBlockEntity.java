/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.transformer;

import org.patryk3211.powergrid.collections.ModdedConfigs;

public class TransformerSmallBlockEntity extends TransformerBlockEntity {
    @Override
    public double coreAl() {
        return ModdedConfigs.server().electricity.smallCoreAl.get();
    }

    @Override
    public double couplingFactor() {
        return ModdedConfigs.server().electricity.smallCoreK.getF();
    }

    @Override
    public void updateCoilBlockState() {
        int coilCount = secondaryCoil.isDefined() ? 2 : primaryCoil.isDefined() ? 1 : 0;
        var state = world.getBlockState(pos);
        if(state.getBlock() instanceof TransformerBlock)
            world.setBlockState(pos, state.withProperty(TransformerBlock.COILS, coilCount), 3);
    }
}
