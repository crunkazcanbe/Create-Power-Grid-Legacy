/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.rheostat;

import net.minecraft.block.material.Material;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.kinetics.base.TunedBlock;
import org.patryk3211.powergrid.utility.VoxelShape;

public class RheostatBlock extends TunedBlock {
    private static final VoxelShape SHAPE_NORTH = VoxelShape.box(0, 0, 0, 16, 2, 16)
            .or(VoxelShape.box(2, 2, 2, 14, 10, 14), VoxelShape.box(5, 10, 5, 11, 16, 11));
    private static final VoxelShape SHAPE_NORTH_BASELESS = VoxelShape.box(5, 0, 5, 11, 2, 11)
            .or(VoxelShape.box(2, 2, 2, 14, 10, 14), VoxelShape.box(5, 10, 5, 11, 16, 11));

    private static final TerminalBoundingBox[] TERMINALS_NORTH = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 10, 2, 0, 12, 4, 1),
            new TerminalBoundingBox(IDecoratedTerminal.TAP, 7, 2, 0, 9, 4, 1),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 4, 2, 0, 6, 4, 1)
    };

    public RheostatBlock() {
        super(Material.IRON);
        setTerminalCollection(tunedNorthTerminals(this, TERMINALS_NORTH, SHAPE_NORTH, SHAPE_NORTH_BASELESS));
        tile(RheostatBlockEntity::new);
    }
}
