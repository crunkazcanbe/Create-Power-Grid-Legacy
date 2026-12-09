/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.sparkgap;

import net.minecraft.block.material.Material;
import org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

public class SparkGapBlock extends HorizontalAxisElectricBlock {
    public static final VoxelShape SHAPE_NORTH = VoxelShape.box(3, 0, 2, 13, 3, 14)
            .or(VoxelShape.box(5, 3, 2.5, 11, 9, 5.5), VoxelShape.box(5, 3, 10.5, 11, 9, 13.5));

    public static final TerminalBoundingBox[] TERMINALS_NORTH = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6.5, 4.5, -0.5, 9.5, 7.5, 2.5),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6.5, 4.5, 13.5, 9.5, 7.5, 16.5)
    };

    public SparkGapBlock() {
        super(Material.WOOD);
        setTerminalCollection(horizontalZTerminals(this, TERMINALS_NORTH, SHAPE_NORTH));
        tile(SparkGapBlockEntity::new);
    }
}
