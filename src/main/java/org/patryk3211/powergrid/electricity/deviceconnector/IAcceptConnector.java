/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.deviceconnector;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A device a Device Connector can be put on: the connector's two terminals become this device's terminals 0 and 1
 * (upstream IAcceptConnector; the cord-plug part, IAcceptCord, belongs to the power cord port).
 */
public interface IAcceptConnector {
    default boolean canConnect(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side) {
        return DeviceConnectorBlock.canSupport(world, pos, state, side);
    }

    default boolean isPolarized() {
        return false;
    }
}
