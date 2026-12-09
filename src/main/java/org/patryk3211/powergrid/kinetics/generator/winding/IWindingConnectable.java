/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.winding;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;

public interface IWindingConnectable {
    boolean canConnect(IBlockState state, EnumFacing side);

    /** Warning! This method doesn't guarantee correct result if sideIn cannot connect. */
    EnumFacing getOtherSide(IBlockState state, EnumFacing sideIn);
}
