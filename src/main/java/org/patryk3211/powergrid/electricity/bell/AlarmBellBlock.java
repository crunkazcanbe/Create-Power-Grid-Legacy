/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.bell;

import net.minecraft.block.material.Material;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

public class AlarmBellBlock extends HorizontalElectricBlock {
    private static final VoxelShape NORTH_SHAPE = VoxelShape.box(4, 4, 0, 12, 12, 6);

    private static final TerminalBoundingBox[] NORTH_TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 11, 0, 7, 13, 1),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 9, 11, 0, 10, 13, 1)
    };

    public AlarmBellBlock() {
        super(Material.IRON);
        setTerminalCollection(horizontalNorthTerminals(this, NORTH_TERMINALS, NORTH_SHAPE));
        tile(AlarmBellBlockEntity::new);
    }
}
