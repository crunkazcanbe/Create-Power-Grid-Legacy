/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.electromagnet;

import net.minecraft.block.material.Material;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.utility.VoxelShape;

/** TODO(merge): implement IAcceptConnector (not on the bottom) once the device connector package is merged. */
public class ElectromagnetBlock extends ElectricBlock implements org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector {
    private static final VoxelShape DOWN_SHAPE = VoxelShape.box(0, 1, 0, 16, 16, 16).or(VoxelShape.box(3.5, -6, 3.5, 12.5, 1, 12.5));

    public ElectromagnetBlock() {
        super(Material.IRON);
        setShape(state -> DOWN_SHAPE);
        tile(ElectromagnetBlockEntity::new);
    }
}
