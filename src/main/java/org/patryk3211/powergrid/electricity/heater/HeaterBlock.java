/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.heater;

import net.minecraft.block.material.Material;
import net.minecraft.util.EnumFacing;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

/**
 * Heating coil. Upstream it has no wire terminals of its own: a Device Connector (IAcceptConnector) plugs into its side.
 * TODO(merge): implement IAcceptConnector once the device connector package is merged.
 */
public class HeaterBlock extends HorizontalElectricBlock implements org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector {
    private static final VoxelShaper SHAPER = VoxelShaper.forHorizontal(VoxelShape.box(0, 0, 5, 16, 16, 11), EnumFacing.NORTH);

    public HeaterBlock() {
        super(Material.IRON);
        setShape(state -> SHAPER.get(state.getValue(HORIZONTAL_FACING)));
        tile(HeaterBlockEntity::new);
    }
}
